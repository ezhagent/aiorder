#!/usr/bin/env python3
"""End-to-end business workflow test against the running backend."""
import json
import urllib.request

BASE = "http://localhost:8080"
passed, failed = [], []


def call(method, path, token=None, body=None):
    req = urllib.request.Request(BASE + path, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", token)
    data = json.dumps(body).encode() if body is not None else None
    try:
        with urllib.request.urlopen(req, data) as resp:
            return json.load(resp)
    except urllib.error.HTTPError as e:
        return json.loads(e.read())


def check(name, cond, detail=""):
    (passed if cond else failed).append(name)
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else f"  -> {detail}"))


# --- login ---
u = call("POST", "/api/auth/login", body={"username": "user", "password": "user123"})
check("user login", u["code"] == 200, u)
ut = u["data"]["tokenValue"]

a = call("POST", "/api/auth/login", body={"username": "admin", "password": "admin123"})
check("admin login", a["code"] == 200, a)
at = a["data"]["tokenValue"]

# --- browse / search ---
r = call("GET", "/api/categories")
check("public categories (5)", r["code"] == 200 and len(r["data"]) == 5, r)

r = call("GET", "/api/products?page=1&size=8&categoryId=2")
check("product list by category", r["code"] == 200 and all(p["categoryId"] == 2 for p in r["data"]["records"]), r)

r = call("GET", "/api/products/search?keyword=SwiftBook")
check("product search", r["code"] == 200 and len(r["data"]["records"]) == 2, r)

r = call("GET", "/api/products?sort=price_asc")
prices = [p["price"] for p in r["data"]["records"]]
check("price sort asc", prices == sorted(prices), prices)

detail = call("GET", "/api/products/5")
check("product detail", detail["code"] == 200 and detail["data"]["name"] == "SwiftBook Pro 14 Laptop", detail)
stock_before = detail["data"]["stock"]

# --- cart ---
r = call("POST", "/api/cart", ut, {"productId": 5, "quantity": 1})
check("add to cart p5", r["code"] == 200, r)
r = call("POST", "/api/cart", ut, {"productId": 19, "quantity": 2})
check("add to cart p19", r["code"] == 200, r)
r = call("POST", "/api/cart", ut, {"productId": 5, "quantity": 2})
check("re-add p5 merges", r["code"] == 200, r)

cart = call("GET", "/api/cart", ut)["data"]
p5_row = next(c for c in cart if c["productId"] == 5)
check("cart merged quantity=3", p5_row["quantity"] == 3, cart)

r = call("POST", "/api/cart", ut, {"productId": 5, "quantity": 999})
check("cart rejects over-stock", r["code"] == 400, r)

r = call("PUT", f"/api/cart/{p5_row['id']}", ut, {"quantity": 1})
check("update cart quantity", r["code"] == 200, r)

# unselect p19 so the order only contains p5
p19_row = next(c for c in cart if c["productId"] == 19)
r = call("PUT", f"/api/cart/{p19_row['id']}/selected", ut, {"selected": 0})
check("unselect cart item", r["code"] == 200, r)

# --- addresses ---
addr = call("GET", "/api/addresses", ut)
check("list addresses", addr["code"] == 200 and len(addr["data"]) == 2, addr)
addr_id = addr["data"][0]["id"]

new_addr = call("POST", "/api/addresses", ut, {
    "receiver": "Alice W", "phone": "13800001111", "province": "Beijing",
    "city": "Beijing", "district": "Haidian", "detailAddress": "1 Test Rd", "isDefault": 1})
check("create default address", new_addr["code"] == 200, new_addr)
addrs = call("GET", "/api/addresses", ut)["data"]
check("only one default address", sum(x["isDefault"] for x in addrs) == 1, addrs)
call("DELETE", f"/api/addresses/{new_addr['data']['id']}", ut)
r = call("PUT", f"/api/addresses/{addr_id}/default", ut)
check("set default back", r["code"] == 200, r)

# other user's address must be rejected on checkout
r = call("POST", "/api/orders", ut, {"addressId": 3})
check("reject foreign address", r["code"] == 400, r)

# --- create order ---
order = call("POST", "/api/orders", ut, {"addressId": addr_id})
check("create order", order["code"] == 200, order)
od = order["data"]
oid = od["id"]
check("order total from DB price", od["totalAmount"] == 7499.00, od)
check("order has 1 item (only selected)", len(od["items"]) == 1 and od["items"][0]["productId"] == 5, od)

stock_after = call("GET", "/api/products/5")["data"]["stock"]
check("stock deducted", stock_after == stock_before - 1, f"{stock_before} -> {stock_after}")

cart = call("GET", "/api/cart", ut)["data"]
check("selected cart items cleared", all(c["productId"] != 5 for c in cart) and len(cart) == 1, cart)

# --- pay ---
r = call("POST", f"/api/orders/{oid}/pay", ut)
check("simulate payment", r["code"] == 200, r)
r = call("POST", f"/api/orders/{oid}/pay", ut)
check("repeated payment rejected", r["code"] == 400, r)
r = call("POST", f"/api/orders/{oid}/cancel", ut)
check("cannot cancel paid order", r["code"] == 400, r)
sales = call("GET", "/api/products/5")["data"]["sales"]
check("sales increased", sales == 61, sales)

# --- admin ships ---
r = call("GET", f"/api/admin/orders?status=PENDING_SHIPMENT", at)
check("admin sees pending shipment", any(o["id"] == oid for o in r["data"]["records"]), r)
r = call("PUT", f"/api/admin/orders/{oid}/ship", at)
check("admin ships order", r["code"] == 200, r)
r = call("PUT", f"/api/admin/orders/{oid}/ship", at)
check("double ship rejected", r["code"] == 400, r)

# --- user confirms receipt ---
st = call("GET", f"/api/orders/{oid}", ut)["data"]["status"]
check("user sees SHIPPED", st == "SHIPPED", st)
r = call("POST", f"/api/orders/{oid}/confirm", ut)
check("confirm receipt", r["code"] == 200, r)

# --- review ---
r = call("POST", "/api/reviews", ut, {"orderId": oid, "productId": 5, "rating": 5, "content": "Excellent laptop!"})
check("create review", r["code"] == 200, r)
r = call("POST", "/api/reviews", ut, {"orderId": oid, "productId": 5, "rating": 4, "content": "dup"})
check("duplicate review rejected", r["code"] == 400, r)
r = call("POST", "/api/reviews", ut, {"orderId": oid, "productId": 19, "rating": 4, "content": "not in order"})
check("review of unpurchased product rejected", r["code"] == 400, r)
r = call("GET", "/api/products/5/reviews")
check("review visible on product page", any("Excellent laptop" in (rv["content"] or "") for rv in r["data"]["records"]), r)

# --- cancel flow restores stock ---
call("POST", "/api/cart", ut, {"productId": 9, "quantity": 2})
s_before = call("GET", "/api/products/9")["data"]["stock"]
cart = call("GET", "/api/cart", ut)["data"]
for c in cart:
    call("PUT", f"/api/cart/{c['id']}/selected", ut, {"selected": 1 if c["productId"] == 9 else 0})
o2 = call("POST", "/api/orders", ut, {"addressId": addr_id})["data"]
s_mid = call("GET", "/api/products/9")["data"]["stock"]
r = call("POST", f"/api/orders/{o2['id']}/cancel", ut)
s_after = call("GET", "/api/products/9")["data"]["stock"]
check("cancel restores stock", s_mid == s_before - 2 and s_after == s_before, f"{s_before}/{s_mid}/{s_after}")
st = call("GET", f"/api/orders/{o2['id']}", ut)["data"]["status"]
check("order CANCELLED", st == "CANCELLED", st)

# --- RBAC ---
r = call("GET", "/api/admin/dashboard", ut)
check("USER blocked from admin API", r["code"] == 403, r)
r = call("GET", "/api/admin/dashboard", at)
d = r["data"]
check("admin dashboard stats", r["code"] == 200 and d["totalProducts"] == 20 and d["totalSales"] > 0, r)
r = call("GET", "/api/orders/1", at)  # order 1 belongs to user id 2, admin id 1
check("cannot read another user's order via user API", r["code"] == 400, r)

# --- admin management smoke ---
c = call("POST", "/api/admin/categories", at, {"name": "Test Category", "sort": 99})
check("admin create category", c["code"] == 200, c)
cid = c["data"]["id"]
p = call("POST", "/api/admin/products", at, {"categoryId": cid, "name": "Temp Product", "price": 9.99, "stock": 5, "status": 0})
check("admin create product (off-shelf)", p["code"] == 200, p)
pid = p["data"]["id"]
r = call("GET", f"/api/products/{pid}")
check("off-shelf product hidden from store", r["code"] == 400, r)
r = call("PUT", f"/api/admin/products/{pid}/status", at, {"status": 1})
check("publish product", r["code"] == 200, r)
r = call("GET", f"/api/products/{pid}")
check("published product visible", r["code"] == 200, r)
r = call("DELETE", f"/api/admin/categories/{cid}", at)
check("category with products cannot be deleted", r["code"] == 400, r)
call("DELETE", f"/api/admin/products/{pid}", at)
r = call("DELETE", f"/api/admin/categories/{cid}", at)
check("empty category deleted", r["code"] == 200, r)

# disable/enable a user
r = call("PUT", "/api/admin/users/3/status", at, {"status": 0})
check("disable user", r["code"] == 200, r)
r = call("POST", "/api/auth/login", body={"username": "user2", "password": "user123"})
check("disabled user cannot log in", r["code"] == 400 and "disabled" in r["message"], r)
call("PUT", "/api/admin/users/3/status", at, {"status": 1})
r = call("POST", "/api/auth/login", body={"username": "user2", "password": "user123"})
check("re-enabled user can log in", r["code"] == 200, r)

# admin review management
r = call("GET", "/api/admin/reviews", at)
check("admin lists reviews", r["code"] == 200 and r["data"]["total"] >= 3, r)

print(f"\n{len(passed)} passed, {len(failed)} failed")
if failed:
    print("FAILED:", failed)
    raise SystemExit(1)
