#!/usr/bin/env python3
"""Generate docs/api.md (full frontend API reference) from the OpenAPI spec.

Regenerate the spec first, then run this script:

    ./mvnw -o test -Dtest=OpenApiDumpTest   # writes target/openapi.json
    python3 tools/generate_api_doc.py       # writes docs/openapi.json + docs/api.md

Access levels (Public / roles) are derived from @PreAuthorize annotations in the
controller sources and the permitAll rules in SecurityConfig, because springdoc
does not expose method security in the OpenAPI document.
"""
import json
import os
import re
import sys
from collections import OrderedDict

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
os.chdir(ROOT)

SPEC_SRC = "target/openapi.json"
SPEC_OUT = "docs/openapi.json"
DOC_OUT = "docs/api.md"
CONTROLLER_DIR = "src/main/java/com/hotel/hotel_reservation_system/controller"
SECURITY_CONFIG = "src/main/java/com/hotel/hotel_reservation_system/config/SecurityConfig.java"

HTTP_METHODS = ("get", "post", "put", "patch", "delete")
ROLE_ORDER = ["CUSTOMER", "STAFF", "ADMIN", "SUPER_ADMIN"]
DUTY_ORDER = ["FRONT_DESK", "HOUSEKEEPING"]

GROUP_ORDER = [
    ("auth-controller", "Authentication"),
    ("availability-controller", "Availability"),
    ("hotel-controller", "Hotel"),
    ("room-type-controller", "Room Types"),
    ("room-controller", "Rooms"),
    ("room-inventory-controller", "Room Inventory"),
    ("facility-controller", "Facilities"),
    ("Reservations", "Reservations (Admin)"),
    ("Customer Reservations", "Customer Reservations"),
    ("Payments", "Payments"),
    ("Receipts", "Receipts"),
    ("Refunds", "Refunds"),
    ("Front Desk", "Front Desk"),
    ("Housekeeping", "Housekeeping"),
    ("Staff Service Requests", "Staff Service Requests"),
    ("Customer Service Requests", "Customer Service Requests"),
    ("Reviews", "Reviews"),
    ("Staff Reviews", "Staff Review Moderation"),
    ("Customer Profile", "Customer Profile"),
    ("Customer Account", "Customer Account"),
    ("Notifications", "Notifications"),
    ("Admin Dashboard", "Admin Dashboard"),
    ("Reports", "Reports"),
    ("Audit Logs", "Audit Logs"),
    ("System Settings", "System Settings"),
    ("Staff Management", "Staff Management"),
]
EXCLUDED_TAGS = {"foundation-test-controller"}


# ---------------------------------------------------------------- source parsing

def load_constants(src):
    consts = {}
    for m in re.finditer(r"private static final String (\w+)\s*=\s*([^;]+);", src):
        consts[m.group(1)] = "".join(re.findall(r'"([^"]*)"', m.group(2)))
    return consts


def annotation_arg(src, start):
    """Return the raw argument text of the annotation starting at `start`."""
    i = src.index("(", start) + 1
    depth = 1
    j = i
    while j < len(src) and depth:
        if src[j] == "(":
            depth += 1
        elif src[j] == ")":
            depth -= 1
        j += 1
    return src[i:j - 1]


def clean_preauth(arg, consts):
    """Turn an annotation argument (literal / constant / concatenation) into SpEL."""
    arg = arg.strip()
    # resolve string literals
    lits = re.findall(r'"([^"]*)"', arg)
    if lits and re.fullmatch(r'(\s*"[^"]*"\s*\+?\s*)+', arg):
        return "".join(lits)
    # resolve constants (with optional surrounding literals)
    expr = arg
    for name, value in consts.items():
        expr = re.sub(r"\b" + name + r"\b", value, expr)
    if '"' in expr:
        expr = "".join(re.findall(r'"([^"]*)"', expr)) if re.fullmatch(
            r'(\s*"[^"]*"\s*\+?\s*)+', arg.replace(expr, '"' + expr + '"')) else expr
    return expr.strip()


def spel_to_label(expr):
    """Convert a Spring Security SpEL expression into a frontend-friendly label."""
    if not expr:
        return None
    if "permitAll" in expr:
        return "Public"
    roles, duties, auth_only = set(), set(), False
    for clause in re.split(r"\s+or\s+", expr):
        for r in re.findall(r"has(?:Any)?Role\('([^']+)'\)", clause):
            roles.add(r)
        for r in re.findall(r"has(?:Any)?Role\(\s*'([^']+)'\s*,\s*'([^']+)'\s*\)", clause):
            roles.update(r)
        for d in re.findall(r"has(?:Any)?Authority\('([^']+)'\)", clause):
            for part in d.split("','"):
                duties.add(part.replace("DUTY_", ""))
        for d in re.findall(r"has(?:Any)?Authority\(\s*'([^']+)'\s*,\s*'([^']+)'\s*\)", clause):
            for part in d:
                duties.add(part.replace("DUTY_", ""))
        if re.search(r"\bisAuthenticated\(\)", clause) and not roles and not duties:
            auth_only = True
    if auth_only and not roles and not duties:
        return "Any authenticated user"
    if not roles and not duties:
        return "Any authenticated user"
    ordered_roles = [r for r in ROLE_ORDER if r in roles] + sorted(roles - set(ROLE_ORDER))
    label = ", ".join(ordered_roles)
    ordered_duties = [d for d in DUTY_ORDER if d in duties] + sorted(duties - set(DUTY_ORDER))
    if ordered_duties:
        label += " (" + "|".join(ordered_duties) + ")"
    return label


def parse_source_access():
    """Return {(method, path): access_label} parsed from controller sources."""
    access = {}
    for fname in sorted(os.listdir(CONTROLLER_DIR)):
        if not fname.endswith(".java"):
            continue
        src = open(os.path.join(CONTROLLER_DIR, fname)).read()
        consts = load_constants(src)

        class_m = re.search(r'@RequestMapping\(\s*"([^"]*)"\s*\)', src)
        class_path = class_m.group(1) if class_m else ""

        header = src[:src.index("public class")]
        class_pre = None
        for pm in re.finditer(r"@PreAuthorize\(", header):
            class_pre = clean_preauth(annotation_arg(src, pm.start()), consts)

        # positions of mapping annotations (path may be the first string literal
        # in the args, e.g. @PostMapping(value = "/x", consumes = ...))
        maps = []
        for m in re.finditer(r"@(Get|Post|Put|Patch|Delete)Mapping(\([^)]*\))?", src):
            args = m.group(2) or ""
            pm = re.search(r'"([^"]*)"', args)
            maps.append((m.start(), m.end(), m.group(1).lower(),
                         pm.group(1) if pm else ""))
        sigs = [m.start() for m in re.finditer(
            r"^\s{4}(?:public|private|protected)\s+[\w<>\[\], .?]+\s+\w+\(", src, re.M)]

        for idx, (start, end, verb, mpath) in enumerate(maps):
            # window: previous method signature end .. this method signature
            prev_end = 0
            for s in sigs:
                if s < start:
                    prev_end = s
                else:
                    break
            next_sig = next((s for s in sigs if s > start), len(src))
            window = src[prev_end:next_sig]

            pre = None
            for pm in re.finditer(r"@PreAuthorize\(", window):
                pre = clean_preauth(annotation_arg(src, pm.start() + prev_end), consts)
            label = spel_to_label(pre) or spel_to_label(class_pre) or "Any authenticated user"

            full = (class_path.rstrip("/") + "/" + mpath.lstrip("/")) if mpath else class_path
            full = re.sub(r"/+", "/", full).rstrip("/") or "/"
            access[(verb.upper(), full)] = label
    return access


def parse_public_rules():
    """Parse permitAll requestMatchers from SecurityConfig."""
    src = open(SECURITY_CONFIG).read()
    rules = []  # (method or None, path)
    for m in re.finditer(r"\.requestMatchers\(([^)]*)\)\s*\.permitAll\(\)", src, re.S):
        args = m.group(1)
        method = None
        mm = re.search(r"HttpMethod\.(\w+)", args)
        if mm:
            method = mm.group(1).upper()
        paths = re.findall(r'"([^"]*)"', args)
        for p in paths:
            if p in ("/**",) or p.startswith("/actuator") or p == "/error" or \
               p.startswith("/v3/") or p.startswith("/swagger"):
                if p in ("/error",):
                    rules.append((None, p))
                continue
            rules.append((method, p))
    # the auth POST list is one requestMatchers with many paths and HttpMethod.POST
    # already handled above; GET-permitAll prefixes too.
    return rules


def is_public(method, path, rules):
    for rm, rp in rules:
        if rm and rm != method:
            continue
        if rp.endswith("/**"):
            prefix = rp[:-2].rstrip("/")
            if path == prefix or path.startswith(prefix + "/"):
                return True
        elif path == rp:
            return True
    return False


# ---------------------------------------------------------------- spec helpers

def load_spec():
    for candidate in (SPEC_SRC, SPEC_OUT):
        if os.path.exists(candidate):
            return json.load(open(candidate))
    sys.exit("No OpenAPI spec found. Run: ./mvnw -o test -Dtest=OpenApiDumpTest")


def make_deref(spec):
    schemas = spec.get("components", {}).get("schemas", {})

    def deref(schema):
        seen = 0
        while isinstance(schema, dict) and "$ref" in schema and seen < 10:
            schema = schemas.get(schema["$ref"].split("/")[-1], {})
            seen += 1
        return schema
    return deref, schemas


def ref_name(schema):
    if isinstance(schema, dict) and "$ref" in schema:
        return schema["$ref"].split("/")[-1]
    return None


def type_of(schema, deref, depth=0):
    if not schema:
        return "any"
    name = ref_name(schema)
    if name:
        return name
    s = deref(schema)
    if "enum" in s:
        return "enum"
    t = s.get("type")
    if t == "array":
        return "array[%s]" % type_of(s.get("items"), deref, depth + 1)
    if t == "string":
        fmt = s.get("format")
        if fmt == "date-time":
            return "date-time"
        if fmt == "date":
            return "date"
        return "string"
    if t in ("integer", "number"):
        return "int" if t == "integer" else "number"
    if t == "boolean":
        return "boolean"
    if "properties" in s or t == "object":
        return "object"
    return "any"


def field_rows(schema, deref, required_parent=None, depth=0):
    """Return list of (name, type, required, notes) for an object schema."""
    if depth > 4:
        return []
    s = deref(schema) if schema else {}
    props = s.get("properties")
    if not props:
        return []
    required = set(s.get("required", []))
    rows = []
    for pname, pschema in props.items():
        ps = deref(pschema)
        ptype = type_of(pschema, deref)
        notes = []
        if ps.get("description"):
            notes.append(ps["description"])
        if "enum" in ps:
            notes.append("one of: " + ", ".join("`%s`" % e for e in ps["enum"]))
        if ps.get("format") in ("password", "binary", "byte"):
            notes.append("format: %s" % ps["format"])
        if ps.get("default") is not None:
            notes.append("default: `%s`" % json.dumps(ps["default"]))
        if ps.get("example") is not None and not ps.get("description"):
            notes.append("example: `%s`" % json.dumps(ps["example"]))
        if ptype == "object" and not ref_name(pschema) and ps.get("properties"):
            sub = field_rows(pschema, deref, depth=depth + 1)
            if sub and depth == 0:
                # flatten one nested level with dotted names for readability
                for sname, stype, sreq, snotes in sub:
                    rows.append((pname + "." + sname, stype,
                                 "yes" if (sname in ps.get("required", []) and pname in required) else
                                 ("yes" if pname in required and sname in ps.get("required", []) else "no"),
                                 snotes))
                continue
        if re.fullmatch(r"[A-Z]\w+", ptype or ""):
            ptype = "[%s](#%s)" % (ptype, slug(ptype))
        rows.append((pname, ptype, "yes" if pname in required else "no", "; ".join(notes)))
    return rows


def md_table(headers, rows):
    out = ["| " + " | ".join(headers) + " |",
           "|" + "|".join([" --- "] * len(headers)) + "|"]
    for r in rows:
        out.append("| " + " | ".join("" if c is None else str(c) for c in r) + " |")
    return "\n".join(out)


def slug(text):
    text = text.lower()
    text = re.sub(r"[^\w\s-]", "", text)
    return re.sub(r"[\s]+", "-", text.strip())


# ---------------------------------------------------------------- auth section

AUTH_SECTION = """## Authentication

Base path: `/api/v1/auth`

Token strategy:

- **Access token**: JWT, sent as `Authorization: Bearer <accessToken>`, short-lived (default 15 minutes; `expiresIn` seconds and `expiresInMs` are returned).
- **Refresh token**: opaque random token, stored hashed (SHA-256) server-side, rotated on every refresh, revoked on logout/password reset.
- Logout invalidates the refresh token; the access JWT stays valid until it expires (no server-side blacklist) — clients must discard both tokens on logout.
- Public auth endpoints are rate-limited (HTTP `429`).

### POST `/api/v1/auth/register` (Public)
Request:
```json
{ "fullName": "string", "email": "user@example.com", "phone": "+85512345678", "password": "Password1!" }
```
Notes: `phone` accepts spaces/`()/-/.`; server normalizes to E.164 (Cambodia `+855`/local `0...` or international `+...`). Password min 8 chars with upper/lower/number/special.
Behavior: creates a `CUSTOMER` account with `emailVerified=false` and sends a verification email. Re-registering an **unverified CUSTOMER** email replaces profile/phone/password and re-sends the email; a verified or non-customer email is rejected (`409`).
Response `200`:
```json
{ "success": true, "message": "Success", "data": { "id": 1, "fullName": "...", "email": "...", "role": "CUSTOMER", "emailVerified": false, "message": "Registration successful. Please verify your email." } }
```
Errors: `400` validation, `409` duplicate, `429` rate limited.

### POST `/api/v1/auth/login` (Public)
Request: `{ "email": "user@example.com", "password": "Password1!" }`
Response `200`:
```json
{
  "success": true, "message": "Success",
  "data": {
    "accessToken": "jwt...", "refreshToken": "opaque...", "tokenType": "Bearer",
    "expiresIn": 900, "expiresInMs": 900000,
    "user": { "id": 1, "fullName": "...", "email": "...", "phone": "+85512345678", "role": "CUSTOMER", "staffDuty": null, "emailVerified": true }
  }
}
```
Errors: `401` invalid credentials / inactive account / email not verified.

### POST `/api/v1/auth/refresh` (Public)
Request: `{ "refreshToken": "opaque..." }`
Response `200`: same token fields as login. Errors: `401` invalid/expired/revoked refresh token.

### POST `/api/v1/auth/logout` (Public, idempotent)
Request: `{ "refreshToken": "opaque..." }` (optional). Response `200`: `{ "success": true, "message": "Logged out", "data": null }`

### POST `/api/v1/auth/verify-email` (Public)
Request: `{ "token": "raw-token-from-email-link" }` → `200` success (welcome email sent). Errors: `400` invalid/expired/used token.

### POST `/api/v1/auth/request-otp` (Public)
Request: `{ "email": "user@example.com" }` → `200` generic success (never reveals whether the account exists). Issues a 6-digit OTP: SHA-256 hashed, 10-minute expiry, max 5 attempts, previous OTPs invalidated. Rate limited.

### POST `/api/v1/auth/verify-otp` (Public)
Request: `{ "email": "user@example.com", "code": "123456" }` → `200` email verified (welcome email sent; OTP becomes single-use). Errors: `400` invalid/expired/used/wrong code (a wrong code counts toward the 5-attempt limit). Rate limited.

### POST `/api/v1/auth/resend-verification` (Public)
Request: `{ "email": "user@example.com" }` → `200` generic success. Rate limited.

### POST `/api/v1/auth/forgot-password` (Public)
Request: `{ "email": "user@example.com" }` → `200` generic success (only verified active accounts receive the email). Rate limited.

### POST `/api/v1/auth/reset-password` (Public)
Request: `{ "token": "raw-token-from-email-link", "newPassword": "NewPassword1!" }` → `200` success (confirmation email sent). Errors: `400` invalid/expired/used token.

### GET `/api/v1/auth/me` (Any authenticated user)
Header: `Authorization: Bearer <accessToken>` → `200` with `AuthUserResponse` (`id, fullName, email, phone, role, staffDuty, emailVerified`). Errors: `401` missing/invalid/expired token.

Security notes:

- JWT secret must be ≥ 32 bytes (`openssl rand -base64 64`).
- Email delivery must be configured for register/verify/reset/OTP flows; failed delivery returns `500` and the client should retry/resend.
- OTP codes and reset/verification tokens are never stored in plaintext (SHA-256 hash only) and are purged by scheduled cleanup.
"""

INTRO = """# StayZen Backend — Full API Reference (v1)

Complete API documentation for frontend clients, generated from the OpenAPI document
(`docs/openapi.json`) plus the security annotations in the source code.

- **Base URL (local dev)**: `http://localhost:8080`
- **API prefix**: `/api/v1`
- **Interactive docs**: `/swagger-ui.html` · **OpenAPI JSON**: `/v3/api-docs`
  (both disabled when running with the `prod` profile)
- **CORS**: allowed origins come from `APP_CORS_ALLOWED_ORIGINS` (default `http://localhost:3000`)

## Request conventions

- All request and response bodies are `application/json` (except file uploads, marked per endpoint).
- Authenticated requests must send `Authorization: Bearer <accessToken>`.

## Response envelope

Every response is wrapped in the same envelope:

```json
{ "success": true, "message": "Success", "data": { }, "timestamp": "2026-12-26T12:00:00Z" }
```

Errors use the same envelope with `success: false`, an error `message`, an optional field-level
`errors` map, and the failing `path`:

```json
{
  "success": false, "message": "Validation failed",
  "errors": { "email": "must be a well-formed email address" },
  "timestamp": "2026-12-26T12:00:00Z", "path": "/api/v1/auth/register"
}
```

### Status codes

| Code | Meaning |
| --- | --- |
| `200` / `201` | Success (`data` present) |
| `400` | Validation or bad input — see `errors` map |
| `401` | Missing, malformed, expired or forged JWT (or bad credentials) |
| `403` | Authenticated but role/duty not allowed (or resource ownership violated) |
| `404` | Resource not found (also returned instead of `403` for resources the caller may not know about) |
| `409` | Conflict (duplicate email, last-admin guard, state conflict) |
| `429` | Rate limited (auth endpoints) |
| `500` / `503` | Server error / dependency unavailable |

## Pagination

List endpoints accept Spring page parameters:

| Query param | Type | Default | Notes |
| --- | --- | --- | --- |
| `page` | int | `0` | zero-based page index |
| `size` | int | (endpoint-specific) | page size |
| `sort` | string | (endpoint-specific) | e.g. `createdAt,desc` |

Paginated responses use this shape (wrapped in the envelope as `data`):

```json
{
  "items": [], "page": 0, "size": 20,
  "totalItems": 0, "totalPages": 0, "hasNext": false, "hasPrevious": false
}
```

Date/time filters on reports and lists use ISO-8601 (`YYYY-MM-DD` or full `date-time`).

## Roles and access levels

| Level shown in this doc | Meaning |
| --- | --- |
| `Public` | No token required |
| `Any authenticated user` | Any valid JWT, any role |
| `CUSTOMER` / `STAFF` / `ADMIN` / `SUPER_ADMIN` | Requires that role (combinations are listed together) |
| `STAFF (FRONT_DESK)` etc. | Staff role restricted to a duty |
| `CUSTOMER, ADMIN, ...` | Any of the listed roles |

Roles: `CUSTOMER`, `STAFF`, `ADMIN`, `SUPER_ADMIN`. Staff additionally carry a duty
(`FRONT_DESK` or `HOUSEKEEPING`) surfaced as `staffDuty` on the user object; JWTs carry
`ROLE_*` and `DUTY_*` authorities.

Ownership rules (customer-owned resources under `/api/v1/me/**`, review authorship, etc.)
are enforced in addition to roles — accessing another user's resource returns `403`/`404`.

{auth}
## Endpoint index

{index}
"""


# ---------------------------------------------------------------- generation

def collect_operations(spec, access_map, public_rules):
    """Group operations by display tag, in documentation order."""
    deref, schemas = make_deref(spec)
    groups = OrderedDict()
    untagged = []
    for path, item in spec["paths"].items():
        for method in HTTP_METHODS:
            op = item.get(method)
            if not op:
                continue
            tags = op.get("tags") or ["(untagged)"]
            tag = tags[0]
            if tag in EXCLUDED_TAGS:
                continue
            verb = method.upper()
            if is_public(verb, path, public_rules):
                level = "Public"
            else:
                level = access_map.get((verb, path), "Any authenticated user")
            groups.setdefault(tag, []).append((verb, path, op, level))
    ordered = OrderedDict()
    for tag, disp in GROUP_ORDER:
        if tag in groups:
            ordered[disp] = groups.pop(tag)
    for tag, ops in groups.items():  # anything unexpected goes last
        ordered[tag] = ops
    return ordered, deref, schemas


def response_info(op, deref):
    """Return (primary_status, data_shape_desc, other_codes)."""
    responses = op.get("responses", {})
    primary, others = None, []
    for code in sorted(responses):
        if code.startswith("2") and primary is None:
            primary = code
        else:
            others.append(code)
    if not primary:
        return None, None, others
    content = responses[primary].get("content", {})
    for ctype, cobj in content.items():
        schema = cobj.get("schema")
        if not schema:
            return primary, "no body", others
        name = ref_name(schema)
        s = deref(schema)
        props = s.get("properties", {})
        if "data" in props:
            data = props["data"]
            dname = ref_name(data)
            if dname:
                return primary, dname, others
            ds = deref(data)
            if ds.get("type") == "array" or "items" in ds:
                iname = ref_name(ds.get("items", {}))
                return primary, ("array of `%s`" % iname) if iname else "array", others
            if "enum" in ds:
                return primary, "enum: " + ", ".join("`%s`" % e for e in ds["enum"]), others
            if ds.get("type") in ("string", "integer", "number", "boolean"):
                return primary, ds["type"], others
            if "properties" in ds:
                return primary, "inline object", others
            return primary, "null", others
        return primary, (name or type_of(schema, deref)), others
    return primary, "no body", others


def request_fields(op, deref):
    rb = op.get("requestBody")
    if not rb:
        return None, None, []
    content = rb.get("content", {})
    for ctype, cobj in content.items():
        schema = cobj.get("schema", {})
        if ctype == "multipart/form-data":
            return ctype, None, field_rows(schema, deref)
        name = ref_name(schema)
        return ctype, name, field_rows(schema, deref)
    return None, None, []


def render_operation(verb, path, op, level, deref, models_used):
    lines = []
    summary = op.get("summary") or ""
    desc = op.get("description") or ""
    if desc and desc != summary:
        summary = (summary + " — " + desc) if summary else desc
    title = "#### `%s %s`" % (verb, path)
    lines.append("%s — **%s**" % (title, level))
    if summary:
        lines.append("")
        lines.append(summary)
    lines.append("")

    params = op.get("parameters", [])
    rows = []
    for p in params:
        schema = p.get("schema", {})
        ps = deref(schema)
        # springdoc collapses Pageable and POJO query objects into one param
        if p.get("name") == "pageable" or type_of(schema, deref) == "Pageable":
            rows.extend([
                ("page", "query", "int", "no", "zero-based page index, default `0`"),
                ("size", "query", "int", "no", "page size, default `20`"),
                ("sort", "query", "string", "no", "e.g. `createdAt,desc`"),
            ])
            continue
        if ps.get("properties"):
            # POJO bound from individual query params — expand its fields
            for fname, ftype, freq, fnotes in field_rows(schema, deref):
                rows.append((fname, "query", ftype, freq, fnotes))
            continue
        ptype = type_of(schema, deref)
        notes = []
        if p.get("description"):
            notes.append(p["description"])
        if "enum" in ps:
            notes.append("one of: " + ", ".join("`%s`" % e for e in ps["enum"]))
        if ps.get("default") is not None:
            notes.append("default `%s`" % json.dumps(ps["default"]))
        if re.fullmatch(r"[A-Z]\w+", ptype or ""):
            ptype = "[%s](#%s)" % (ptype, slug(ptype))
        rows.append((p.get("name"), p.get("in"), ptype,
                     "yes" if p.get("required") else "no", "; ".join(notes)))
    if rows:
        lines.append(md_table(["Param", "In", "Type", "Required", "Notes"], rows))
        lines.append("")

    ctype, body_ref, rows = request_fields(op, deref)
    if ctype:
        label = "Request body" if ctype == "application/json" else "Request body (`%s`)" % ctype
        if body_ref:
            label += " — `%s`" % body_ref
            models_used.add(body_ref)
        lines.append("**%s**" % label)
        lines.append("")
        if rows:
            lines.append(md_table(["Field", "Type", "Required", "Notes"], rows))
        else:
            lines.append("_No documented fields._")
        lines.append("")

    primary, data_shape, others = response_info(op, deref)
    if primary:
        resp_line = "**Response `%s`**" % primary
        if data_shape and data_shape != "no body":
            if re.fullmatch(r"[A-Z]\w+", data_shape or ""):
                models_used.add(data_shape)
                resp_line += ": `data` is [`%s`](#%s)" % (data_shape, slug(data_shape))
            else:
                resp_line += ": `data` is %s" % data_shape
        lines.append(resp_line)
        lines.append("")
    if others:
        lines.append("Also: `%s`." % "`, `".join(sorted(others)))
        lines.append("")
    return "\n".join(lines)


def render_models(models_used, deref, schemas):
    """Render the data-model appendix for all transitively referenced schemas."""
    # transitively expand
    pending = set(models_used)
    seen = set()
    while pending:
        name = pending.pop()
        if name in seen or name not in schemas:
            continue
        seen.add(name)
        s = schemas[name]
        for prop in (s.get("properties") or {}).values():
            n = ref_name(prop)
            if n:
                pending.add(n)
            if deref(prop).get("type") == "array":
                n = ref_name(deref(prop).get("items", {}))
                if n:
                    pending.add(n)
    # skip ApiResponse wrappers (uniform envelope) and pure request wrappers already shown inline
    models = sorted(n for n in seen if not n.startswith("ApiResponse")
                    and n not in ("PageResponse",))
    out = ["## Data models", "",
           "Field tables for every object referenced by the endpoints above "
           "(the envelope itself is described in *Response envelope*).", ""]
    for name in models:
        s = schemas[name]
        if "enum" in s:
            out.append("### `%s`" % name)
            out.append("")
            out.append("String enum: " + ", ".join("`%s`" % e for e in s["enum"]))
            out.append("")
            continue
        rows = field_rows({"$ref": "#/components/schemas/" + name}, deref)
        out.append("### `%s`" % name)
        out.append("")
        if rows:
            out.append(md_table(["Field", "Type", "Required", "Notes"], rows))
        elif s.get("type") == "array":
            out.append("Array of `%s`." % (ref_name(s.get("items", {})) or "any"))
        else:
            out.append("_No fields (empty object or primitive alias)._")
        out.append("")
    return "\n".join(out), models


def main():
    spec = load_spec()
    access_map = parse_source_access()
    public_rules = parse_public_rules()
    groups, deref, schemas = collect_operations(spec, access_map, public_rules)

    # keep docs/openapi.json in sync with the spec that produced this document
    if os.path.exists(SPEC_SRC):
        with open(SPEC_SRC) as src, open(SPEC_OUT, "w") as dst:
            dst.write(src.read())

    auth_group = groups.pop("Authentication", [])
    # Authentication is documented by hand in AUTH_SECTION; make sure every auth
    # endpoint appears there.
    auth_paths = {(v, p) for v, p, _, _ in auth_group}
    hand_paths = set(re.findall(r"### `(GET|POST|PUT|PATCH|DELETE) `(/api/v1/auth/[^`]+)`",
                                AUTH_SECTION))
    # (regex above is intentionally simple; verify below)
    missing = [f"{v} {p}" for v, p in sorted(auth_paths)
               if ("### %s `%s`" % (v, p)) not in AUTH_SECTION]
    if missing:
        print("WARNING: auth endpoints not covered in hand-written section:", missing)

    models_used = set()
    sections = []
    index_rows = []
    for disp, ops in groups.items():
        anchor = slug(disp)
        index_rows.append((disp, len(ops), "#%s" % anchor))
        body = []
        for verb, path, op, level in sorted(ops, key=lambda o: (o[1], o[0])):
            body.append(render_operation(verb, path, op, level, deref, models_used))
        sections.append("## %s\n\n%d endpoint(s).\n\n%s" % (disp, len(ops), "\n\n".join(body)))

    # models referenced by auth section? (AuthUserResponse etc. via GET /me)
    models_used.add("AuthUserResponse")

    index = md_table(["Section", "Endpoints", "Link"],
                     [(d, c, "[%s](%s)" % (d, a)) for d, c, a in index_rows])
    intro = INTRO.replace("{auth}", AUTH_SECTION).replace("{index}", index)
    models_md, models = render_models(models_used, deref, schemas)

    doc = intro + "\n" + "\n\n".join(sections) + "\n\n" + models_md + "\n"
    with open(DOC_OUT, "w") as f:
        f.write(doc)

    total = sum(len(ops) for ops in groups.values()) + len(auth_group)
    print("Wrote %s (%d lines) — %d endpoints, %d models" %
          (DOC_OUT, doc.count("\n"), total, len(models)))
    if missing:
        sys.exit(1)


if __name__ == "__main__":
    main()
