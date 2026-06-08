# Prod API smoke test - read-only + auth-rejection checks. No real writes.
import json, sys, urllib.request, urllib.error

BASE = "https://sexualhealthformen.com/api"
results = []

def call(method, path, token=None, body=None, expect=None, label=None, raw_body=None):
    url = BASE + path
    data = None
    headers = {"Accept": "application/json"}
    if body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    if raw_body is not None:
        data = raw_body
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            status = r.status
            payload = r.read().decode(errors="replace")
    except urllib.error.HTTPError as e:
        status = e.code
        payload = e.read().decode(errors="replace")
    except Exception as e:
        results.append((label or f"{method} {path}", "ERROR", str(e)))
        return None, None
    ok = (status in expect) if isinstance(expect, (list, tuple)) else (status == expect)
    results.append((label or f"{method} {path}", "PASS" if ok else "FAIL",
                    f"got {status}, expected {expect}"))
    try:
        return status, json.loads(payload)
    except Exception:
        return status, payload

# ---------- logins ----------
def login(email, pw, who):
    s, j = call("POST", "/auth/login", body={"email": email, "password": pw},
                expect=200, label=f"POST /auth/login ({who})")
    tok = None
    if isinstance(j, dict):
        tok = (j.get("data") or {}).get("token") or j.get("token")
    return tok

admin_t = login("admin@gmail.com", "1359abcd", "admin")
mod_t   = login("moderator@sexualhealthformen.com", "ModPass123", "moderator")
mem_t   = login("james@example.com", "Password123", "member")
bad_s, _ = call("POST", "/auth/login", body={"email": "admin@gmail.com", "password": "wrong"},
                expect=[400, 401], label="POST /auth/login (bad password -> reject)")

# ---------- auth ----------
call("GET", "/auth/me", token=mem_t, expect=200)
call("GET", "/auth/me", expect=401, label="GET /auth/me (no token -> 401)")
call("POST", "/auth/register", body={}, expect=400, label="POST /auth/register (empty -> 400)")
call("POST", "/auth/reset-password", body={"token": "bogus", "password": "Xx12345678"},
     expect=[400, 401, 404], label="POST /auth/reset-password (bogus token -> reject)")

# ---------- sexual-health topics ----------
s, j = call("GET", "/sexual-health/topics", expect=200)
topic_slug = None
if isinstance(j, dict):
    arr = j.get("data") or []
    if isinstance(arr, dict): arr = arr.get("data") or []
    if arr: topic_slug = arr[0].get("slug")
call("GET", f"/sexual-health/topics/view/{topic_slug or 'erectile-dysfunction'}", expect=200)
call("GET", "/sexual-health/topics/view/zzz-nonexistent", expect=404,
     label="GET /sexual-health/topics/view/:slug (missing -> 404)")

# ---------- blog ----------
s, j = call("GET", "/blog/posts?page=1&limit=5", expect=200)
blog_slug, blog_id = None, None
if isinstance(j, dict):
    d = j.get("data")
    arr = d.get("data") if isinstance(d, dict) else d
    if arr:
        blog_slug = arr[0].get("slug"); blog_id = arr[0].get("id")
call("GET", f"/blog/posts/view/{blog_slug or 'x'}", expect=200)
call("GET", "/blog/posts/view/zzz-nonexistent", expect=404,
     label="GET /blog/posts/view/:slug (missing -> 404)")
call("POST", "/blog/posts", token=mem_t, body={"title": "x"}, expect=403,
     label="POST /blog/posts (member -> 403)")
call("POST", "/blog/posts", body={"title": "x"}, expect=401,
     label="POST /blog/posts (anon -> 401)")
call("PUT", "/blog/posts/update/00000000-0000-0000-0000-000000000000", body={}, expect=401,
     label="PUT /blog/posts/update/:id (anon -> 401)")
call("DELETE", "/blog/posts/delete/00000000-0000-0000-0000-000000000000", expect=401,
     label="DELETE /blog/posts/delete/:id (anon -> 401)")
call("POST", "/blog/posts/generate", token=mem_t, body={}, expect=403,
     label="POST /blog/posts/generate (member -> 403)")

# ---------- news ----------
s, j = call("GET", "/news?page=1&limit=5", expect=200)
news_slug, news_id = None, None
if isinstance(j, dict):
    d = j.get("data")
    arr = d.get("data") if isinstance(d, dict) else d
    if arr:
        news_slug = arr[0].get("slug"); news_id = arr[0].get("id")
call("GET", f"/news/view/slug/{news_slug or 'x'}", expect=200)
if news_id:
    call("GET", f"/news/view/{news_id}", expect=200)
call("GET", "/news/view/slug/zzz-nonexistent", expect=404,
     label="GET /news/view/slug/:slug (missing -> 404)")
call("POST", "/news/trigger-scrape", token=mem_t, expect=403,
     label="POST /news/trigger-scrape (member -> 403)")

# ---------- community ----------
s, j = call("GET", "/community/topics?page=1&limit=5", expect=200)
forum_id = None
if isinstance(j, dict):
    d = j.get("data")
    arr = d.get("data") if isinstance(d, dict) else d
    if arr: forum_id = arr[0].get("id")
call("GET", "/community/stats", expect=200)
if forum_id is not None:
    call("GET", f"/community/topics/view/{forum_id}", expect=200)
    call("GET", f"/community/topics/replies/{forum_id}", expect=200)
call("GET", "/community/topics/view/999999", expect=404,
     label="GET /community/topics/view/:id (missing -> 404)")
call("POST", "/community/topics", body={"title": "x"}, expect=401,
     label="POST /community/topics (anon -> 401)")
call("PUT", "/community/topics/pin/1", token=mem_t, expect=403,
     label="PUT /community/topics/pin/:id (member -> 403)")
call("PUT", "/community/topics/lock/1", token=mem_t, expect=403,
     label="PUT /community/topics/lock/:id (member -> 403)")
call("POST", "/community/topics/replies/1", body={"content": "x"}, expect=401,
     label="POST /community/topics/replies/:topicId (anon -> 401)")

# ---------- comments ----------
if blog_id:
    call("GET", f"/comments/blog/{blog_id}", expect=200)
if news_id:
    call("GET", f"/comments/news/{news_id}", expect=200)
call("POST", f"/comments/blog/{blog_id or '00000000-0000-0000-0000-000000000000'}",
     body={"content": "x"}, expect=401, label="POST /comments/blog/:id (anon -> 401)")
call("PUT", "/comments/update/00000000-0000-0000-0000-000000000000", body={}, expect=401,
     label="PUT /comments/update/:id (anon -> 401)")
call("DELETE", "/comments/delete/00000000-0000-0000-0000-000000000000", expect=401,
     label="DELETE /comments/delete/:id (anon -> 401)")

# ---------- flags ----------
call("GET", "/flags", token=mod_t, expect=200, label="GET /flags (moderator)")
call("GET", "/flags", token=mem_t, expect=403, label="GET /flags (member -> 403)")
call("POST", "/flags", body={}, expect=401, label="POST /flags (anon -> 401)")
call("PUT", "/flags/review/00000000-0000-0000-0000-000000000000", token=mem_t, expect=403,
     label="PUT /flags/review/:id (member -> 403)")

# ---------- bookmarks ----------
call("GET", "/bookmarks", token=mem_t, expect=200, label="GET /bookmarks (member)")
call("GET", "/bookmarks", expect=401, label="GET /bookmarks (anon -> 401)")
call("POST", "/bookmarks", body={}, expect=401, label="POST /bookmarks (anon -> 401)")
call("DELETE", "/bookmarks/delete/00000000-0000-0000-0000-000000000000", expect=401,
     label="DELETE /bookmarks/delete/:id (anon -> 401)")

# ---------- users ----------
call("GET", "/users/me", token=mem_t, expect=200)
call("PUT", "/users/me", expect=401, body={}, label="PUT /users/me (anon -> 401)")
call("DELETE", "/users/me", expect=401, label="DELETE /users/me (anon -> 401)")
call("GET", "/users/view/james", expect=[200, 404], label="GET /users/view/:username")
call("GET", "/users?page=1&limit=5", token=admin_t, expect=200, label="GET /users (admin)")
call("GET", "/users?page=1&limit=5", token=mem_t, expect=403, label="GET /users (member -> 403)")
call("GET", "/users/view-by-id/00000000-0000-0000-0000-000000000000", token=admin_t,
     expect=404, label="GET /users/view-by-id/:id (admin, missing -> 404)")
call("PUT", "/users/update/00000000-0000-0000-0000-000000000000", token=mem_t, body={},
     expect=403, label="PUT /users/update/:id (member -> 403)")
call("DELETE", "/users/delete/00000000-0000-0000-0000-000000000000", token=mem_t,
     expect=403, label="DELETE /users/delete/:id (member -> 403)")

# ---------- admin ----------
call("GET", "/admin/stats", token=admin_t, expect=200, label="GET /admin/stats (admin)")
call("GET", "/admin/stats", token=mem_t, expect=403, label="GET /admin/stats (member -> 403)")

# ---------- journey (validation-level only; no LLM spend) ----------
call("POST", "/journey/start", body={}, expect=400,
     label="POST /journey/start (empty -> 400, no LLM spend)")
call("POST", "/journey/next", body={}, expect=400,
     label="POST /journey/next (empty -> 400)")
call("POST", "/journey/transcribe", raw_body=b"", expect=[400, 503],
     label="POST /journey/transcribe (no audio -> 400/503)")

# ---------- contact (validation-level only; no email sent) ----------
call("POST", "/contact", body={}, expect=400,
     label="POST /contact (empty -> 400, no email sent)")

# ---------- report ----------
passed = sum(1 for r in results if r[1] == "PASS")
failed = [r for r in results if r[1] != "PASS"]
print(f"\n{'='*72}\nRESULTS: {passed}/{len(results)} passed")
for name, st, detail in results:
    mark = {"PASS": "+", "FAIL": "X", "ERROR": "!"}[st]
    print(f" [{mark}] {st:5} {name:60} {detail if st != 'PASS' else ''}")
sys.exit(0 if not failed else 1)
