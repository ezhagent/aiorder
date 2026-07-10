#!/usr/bin/env python3
"""Mock OpenAI-compatible chat/completions server for agent runtime testing.

Stdlib-only. Register it as a provider with base URL http://127.0.0.1:9001/v1
(see docs/agent/agent-test-plan.md). Responses are scripted, keyed by marker
strings (MOCK:XXX) in the last real user message:

  (none)        search_products -> final PRODUCT_GRID from tool-result ids
  MOCK:CHAT     direct answer, no tools
  MOCK:SHIFT    direct answer with intentShift=true (clears the workspace)
  MOCK:COMPARE  compare_products(5,6,21) -> COMPARISON_TABLE (spec rows)
  MOCK:CART     prepare_add_to_cart(productId=3) -> confirm card
  MOCK:CARTMULTI prepare_add_to_cart(items 3,7,8) -> checkbox confirm card
  MOCK:CARTFIVE prepare_add_to_cart(quantity=5); passes the prepare review,
                the confirm-time review denies qty == 5 (see below)
  MOCK:DENY     prepare_add_to_cart(quantity=6); safety mock denies qty >= 6
  MOCK:CHECKOUT prepare_checkout(from cart) -> checkout preview
  MOCK:PAY      prepare_pay_order (latest unpaid order) -> payment card
  MOCK:CTX      echoes which context fields reached the system prompt
  MOCK:WEB      web_search("...") then echoes the tool outcome (WEB:total=N /
                WEB:error). GET /websearch serves DuckDuckGo-Lite-shaped HTML
                so the backend can be started with
                -Dmall.agent.web-search-url=http://127.0.0.1:9001/websearch
                for a fully offline, deterministic test
  MOCK:RESEARCH research_product_reviews(productId=3) then echoes
                "RESEARCH:sources=N;model=BOOL" and plans a SOURCE_LIST from
                the returned source urls. The REVIEW_RESEARCHER sub-agent call
                ("RESEARCH_TASK:") returns findings citing the first provided
                source url (invalid-url findings are dropped by the backend)
  MOCK:BADARGS  search_products(maxPrice="cheap") then corrected retry
  MOCK:BADTOOL  calls misspelled tool "search_product" (repair_tool_selection)
  MOCK:BADJSON  non-JSON final answer, valid JSON only after strict reprompt
  MOCK:EMPTY    search that matches nothing (relax_constraints path)
  MOCK:BOMB     always calls tools (budget-exhaustion path)
  MOCK:TIMEOUT  sleeps 8s per call (set provider timeout below that)

Safety calls:
  "PROPOSED_ACTION:" (in-run review)      DENY when arguments contain
                                          "quantity": 6+, else ALLOW
  "CONFIRM_ACTION:" (confirm-time review) DENY when the final payload contains
                                          "quantity": 5 or 6+, else ALLOW —
                                          quantity 5 slips past the prepare
                                          review so tests can exercise the
                                          confirm-time deny path
Recovery calls ("FAILED_STEP:") pick the first available skill.
"Reply with the single word OK." / ping support the admin connection test.
"""
import json
import re
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = 9001


def completion(content=None, tool_calls=None):
    msg = {"role": "assistant", "content": content}
    if tool_calls:
        msg["tool_calls"] = [
            {"id": f"call_{i}", "type": "function",
             "function": {"name": n, "arguments": json.dumps(a)}}
            for i, (n, a) in enumerate(tool_calls)]
    return {"id": "chatcmpl-mock", "object": "chat.completion", "model": "mock-1",
            "choices": [{"index": 0,
                         "finish_reason": "tool_calls" if tool_calls else "stop",
                         "message": msg}]}


def final(message, components=None, intent_shift=False):
    doc = {"message": message}
    if intent_shift:
        doc["intentShift"] = True
    if components:
        doc["uiPlan"] = {"components": components}
    return completion(content=json.dumps(doc))


def grid(ids):
    return {"type": "PRODUCT_GRID", "productIds": ids}


SUGGEST = {"type": "SUGGESTED_QUESTIONS",
           "questions": ["Anything cheaper?", "Compare the top two"]}


def tool_result_ids(messages):
    """product ids that appeared in tool-result messages"""
    ids = []
    for m in messages:
        if m.get("role") != "tool":
            continue
        try:
            doc = json.loads(m.get("content") or "{}")
        except ValueError:
            continue
        for p in doc.get("products", []) + doc.get("items", []):
            for key in ("id", "productId"):
                if isinstance(p.get(key), int) and p[key] not in ids:
                    ids.append(p[key])
        if isinstance(doc.get("product"), dict) and isinstance(doc["product"].get("id"), int):
            if doc["product"]["id"] not in ids:
                ids.append(doc["product"]["id"])
    return ids


def last_tool_error(messages):
    for m in reversed(messages):
        if m.get("role") == "tool":
            return '"error"' in (m.get("content") or "")
    return False


def orchestrate(marker, messages):
    has_tool_result = any(m.get("role") == "tool" for m in messages)

    if marker == "MOCK:CHAT":
        return final("Hello! Ask me about products, orders or checkout.")
    if marker == "MOCK:SHIFT":
        return final("Okay, switching to a new topic.", [SUGGEST], intent_shift=True)
    if marker == "MOCK:CTX":
        system = messages[0].get("content", "") if messages else ""
        fields = [f for f in ("unpaidOrders", "pendingConfirmations",
                              "recentActionOutcomes") if f in system]
        return final("CTX:" + ",".join(fields))
    if marker == "MOCK:RESEARCH":
        if not has_tool_result:
            return completion(tool_calls=[("research_product_reviews", {
                "productId": 3, "question": "overall rating", "focus": "reviews"})])
        for m in reversed(messages):
            if m.get("role") == "tool":
                try:
                    doc = json.loads(m.get("content") or "{}")
                except ValueError:
                    doc = {}
                if "error" in doc:
                    return final("RESEARCH:error " + str(doc["error"])[:80])
                sources = doc.get("sources", [])
                comps = [{"type": "SOURCE_LIST",
                          "sources": [{"title": s.get("title", ""),
                                       "url": s.get("url", "")}
                                      for s in sources[:3]]
                          + [{"title": "fabricated", "url": "https://evil.example/fake"}]},
                         SUGGEST]
                return final(f"RESEARCH:sources={len(sources)}"
                             f";model={str(doc.get('researchModelUsed')).lower()}"
                             f";findings={len(doc.get('findings', []))}", comps)
        return final("RESEARCH:error no tool result")
    if marker == "MOCK:WEB":
        if not has_tool_result:
            return completion(tool_calls=[("web_search", {
                "query": "Intel Core i7-13700H vs i5-1340P performance"})])
        for m in reversed(messages):
            if m.get("role") == "tool":
                try:
                    doc = json.loads(m.get("content") or "{}")
                except ValueError:
                    doc = {}
                if "error" in doc:
                    return final("WEB:error " + str(doc["error"])[:80])
                return final(f"WEB:total={doc.get('total', 0)} "
                             + "; ".join(r.get("title", "")
                                         for r in doc.get("results", [])))
        return final("WEB:error no tool result")
    if marker == "MOCK:BOMB":
        return completion(tool_calls=[("search_products", {"keyword": "bomb"})])
    if marker == "MOCK:TIMEOUT":
        time.sleep(8)
        return final("too late")
    if marker == "MOCK:BADJSON":
        if not has_tool_result and "Output ONLY the JSON" not in json.dumps(messages[-1]):
            return completion(content="Sure! Here are great picks (not JSON at all)")
        return final("Recovered: here is the JSON you asked for.", [SUGGEST])

    if not has_tool_result:
        first = {
            "MOCK:COMPARE": ("compare_products", {"productIds": [5, 6, 21]}),
            "MOCK:CART": ("prepare_add_to_cart", {"productId": 3, "quantity": 1}),
            "MOCK:CARTMULTI": ("prepare_add_to_cart", {"items": [
                {"productId": 3, "quantity": 1},
                {"productId": 7, "quantity": 1},
                {"productId": 8, "quantity": 2}]}),
            "MOCK:CARTFIVE": ("prepare_add_to_cart", {"productId": 3, "quantity": 5}),
            "MOCK:DENY": ("prepare_add_to_cart", {"productId": 3, "quantity": 6}),
            "MOCK:CHECKOUT": ("prepare_checkout", {}),
            "MOCK:PAY": ("prepare_pay_order", {}),
            "MOCK:BADARGS": ("search_products", {"keyword": "earbuds",
                                                 "maxPrice": "cheap"}),
            "MOCK:BADTOOL": ("search_product", {"keyword": "earbuds"}),
            "MOCK:EMPTY": ("search_products", {"keyword": "zzzznothingzzz",
                                               "maxPrice": 1}),
            "MOCK:FOREIGN": ("get_order_status", {"orderId": 1}),
        }.get(marker, ("search_products", {"keyword": "earbuds", "maxPrice": 500}))
        return completion(tool_calls=[first])

    if marker == "MOCK:BADARGS" and last_tool_error(messages):
        return completion(tool_calls=[("search_products",
                                       {"keyword": "earbuds", "maxPrice": 500})])
    if marker == "MOCK:DENY" and last_tool_error(messages):
        return final("Sorry, that action was blocked by the safety policy.")
    if marker in ("MOCK:CART", "MOCK:CARTMULTI", "MOCK:CARTFIVE", "MOCK:CHECKOUT",
                  "MOCK:PAY"):
        return final("Please confirm the prepared action below.", [SUGGEST])
    if marker == "MOCK:COMPARE":
        return final("Here is a side-by-side laptop comparison.",
                     [{"type": "COMPARISON_TABLE", "productIds": [5, 6, 21],
                       "dimensions": ["price", "CPU", "RAM", "Weight"]}, SUGGEST])
    if marker == "MOCK:EMPTY":
        return final("I could not find matching products, even after relaxing "
                     "the filters. Try different keywords.", [SUGGEST])
    if marker == "MOCK:FOREIGN":
        return final("I could not find that order in your account.")

    ids = tool_result_ids(messages)
    return final("Here are some options that match your request.",
                 [grid(ids[:6]), SUGGEST] if ids else [SUGGEST])


def respond(body):
    messages = body.get("messages", [])
    users = [m for m in messages if m.get("role") == "user"]
    last_user = (users[-1].get("content") or "") if users else ""

    # admin connection test
    if "Reply with the single word OK." in last_user:
        return completion(content="OK")
    if "Call the ping tool now." in last_user:
        return completion(tool_calls=[("ping", {})])

    # safety guardian: in-run proposal review
    if last_user.startswith("PROPOSED_ACTION:"):
        qty = re.search(r'"quantity"\s*:\s*(\d+)', last_user)
        if qty and int(qty.group(1)) >= 6:
            return completion(content=json.dumps(
                {"decision": "DENY", "reasonCode": "MOCK_QUANTITY_LIMIT"}))
        return completion(content=json.dumps(
            {"decision": "ALLOW", "reasonCode": "MOCK_OK"}))

    # safety guardian: confirm-time review of the user's final selection
    # (also covers admin repair reviews, which never carry a quantity field)
    if last_user.startswith("CONFIRM_ACTION:"):
        quantities = [int(q) for q in
                      re.findall(r'"quantity"\s*:\s*(\d+)', last_user)]
        if any(q >= 5 for q in quantities):
            return completion(content=json.dumps(
                {"decision": "DENY", "reasonCode": "MOCK_CONFIRM_QUANTITY_LIMIT"}))
        return completion(content=json.dumps(
            {"decision": "ALLOW", "reasonCode": "MOCK_CONFIRM_OK"}))

    # review researcher sub-agent
    if last_user.startswith("RESEARCH_TASK:"):
        try:
            task = json.loads(last_user[len("RESEARCH_TASK:"):])
            first = task.get("searchResults", [{}])[0]
        except ValueError:
            first = {}
        return completion(content=json.dumps({
            "summary": "Reviewers consistently praise it; minor gripes about the case.",
            "findings": [
                {"point": "Noise cancelling rated excellent for the price",
                 "sentiment": "positive",
                 "sourceTitle": first.get("title", ""),
                 "sourceUrl": first.get("url", "")},
                {"point": "fabricated claim with invented source",
                 "sentiment": "positive",
                 "sourceTitle": "fake",
                 "sourceUrl": "https://evil.example/fake"}],
            "videos": [],
            "confidence": "medium"}))

    # recovery manager
    if last_user.startswith("FAILED_STEP:"):
        skills = re.search(r'"availableSkills"\s*:\s*\[\s*"([^"]+)"', last_user)
        skill = skills.group(1) if skills else "ask_clarification"
        return completion(content=json.dumps({"skill": skill}))

    # orchestrator: marker comes from any user message in the conversation
    marker = None
    for m in users:
        found = re.search(r"MOCK:[A-Z]+", m.get("content") or "")
        if found:
            marker = found.group(0)
    return orchestrate(marker, messages)


SEARCH_HTML = """<html><body><table>
<tr><td><a rel="nofollow" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.org%2Fi7-13700h&amp;rut=x" class='result-link'>i7-13700H benchmark &amp; specs</a></td></tr>
<tr><td class='result-snippet'>The <b>i7-13700H</b> has 14 cores and scores about 40% higher in multi-core tests.</td></tr>
<tr><td><a rel="nofollow" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.org%2Fpulse-earbuds&amp;rut=x" class='result-link'>Pulse Wireless Earbuds long-term review</a></td></tr>
<tr><td class='result-snippet'>After three months the <b>Pulse Wireless Earbuds</b> still impress with their noise cancelling.</td></tr>
<tr><td><a rel="nofollow" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.org%2Fi5-1340p&amp;rut=x" class='result-link'>i5-1340P review</a></td></tr>
<tr><td class='result-snippet'>The <b>i5-1340P</b> is a 12-core efficiency-focused mobile CPU.</td></tr>
</table></body></html>"""


class Handler(BaseHTTPRequestHandler):

    def do_GET(self):
        # DuckDuckGo-Lite-shaped page for offline web_search tests
        if not self.path.startswith("/websearch"):
            self.send_error(404)
            return
        data = SEARCH_HTML.encode()
        self.send_response(200)
        self.send_header("Content-Type", "text/html")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_POST(self):
        if not self.path.endswith("/chat/completions"):
            self.send_error(404)
            return
        length = int(self.headers.get("Content-Length", 0))
        try:
            body = json.loads(self.rfile.read(length))
            payload = respond(body)
        except Exception as e:  # noqa: BLE001 - always answer, this is a mock
            payload = completion(content=f"mock error: {e}")
        data = json.dumps(payload).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def log_message(self, fmt, *args):  # quiet
        pass


if __name__ == "__main__":
    print(f"mock LLM server on http://127.0.0.1:{PORT}/v1/chat/completions")
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
