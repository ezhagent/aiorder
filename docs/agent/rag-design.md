# RAG Design

Status: accepted (direction) · 2026-07-07 · Implementation phase: P2

## Decision: Option B — SQL + Vector Hybrid

Pure vector RAG (Option A) is rejected: price, stock, and structured specs must
come from the relational catalog, not similarity search. Option C (relation
graph) is a later extension once compatibility/alternative relations exist.

```
Query Understanding → Constraint Extraction
   ├─ Structured retrieval: SQL over product/category (price, stock, specs)
   └─ Semantic retrieval:   vector search over descriptions/FAQ/review summaries
→ Merge (union, structured filters are hard constraints)
→ Rerank (structured match score + semantic score + sales prior)
→ DB re-hydration (ALL user-visible facts re-read from MySQL)
→ Context assembly (compact briefs, ≤ context pack budget)
```

## Current phase reality check

The catalog is ~20 products. `search_products` (SQL keyword/price/category
retrieval) **is** the structured retrieval arm and is fully sufficient now; the
vector arm is deferred to P2 and this document fixes its design so it can be
added without rework.

## P2 vector arm decisions (§23.5)

- **Chunking:** product description = 1 chunk per product (they are short);
  FAQ = 1 chunk per Q/A pair; reviews are summarized per product first
  (periodic job) and the summary is 1 chunk — individual reviews are too noisy.
- **Grouping:** every chunk carries `product_id` metadata; retrieval returns
  product IDs, then MySQL hydration.
- **Embedding updates:** on product create/update, re-embed that product's
  chunks (event-driven, synchronous is fine at this scale); nightly reconcile.
- **Unpublished products:** vector hits are filtered by a final
  `status=ON_SALE` SQL check (hydration step) — the index may lag safely.
- **Price/stock guarantee:** vectors never store price/stock; those fields are
  only ever read from MySQL at hydration.
- **Reranker placement:** after merge, before hydration; v1 = weighted-sum
  score (no model), model reranker only if quality demands it.
- **Context pack cap:** retrieval contributes ≤ 2 000 of the ~6 000-token pack.
- **Evidence references:** tool results carry `sourceRefs:[{type:"product",id}]`
  so the UI/trace can show provenance.
- **Degradation:** vector store down → structured arm only (exactly today's
  behaviour); retrieval empty → relax_constraints skill.
- **Storage:** SQLite-based or in-process embedding index would exceed the VM's
  RAM comfort zone with a real embedding model — P2 will use the provider's
  embeddings API + a simple MySQL float-array table with brute-force cosine
  (fine for ≤ a few thousand products); no dedicated vector DB.
