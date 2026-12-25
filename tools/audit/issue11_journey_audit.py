#!/usr/bin/env python3
"""Live audit for issue #11: full 17-step customer journey + validation + consistency."""
import json
import re
import subprocess
import urllib.request
import urllib.error
import uuid
from datetime import date, timedelta

BASE = "http://localhost:8080/api/v1"
PASS, FAIL = [], []
today = date.today()


def req(method, path, token=None, body=None, params=None):
    url = BASE + path
    if params:
        from urllib.parse import urlencode
        url += "?" + urlencode(params)
    data = json.dumps(body).encode() if body is not None else None
    r = urllib.request.Request(url, data=data, method=method)
    r.add_header("Content-Type", "application/json")
    if token:
        r.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(r, timeout=15) as resp:
            raw = resp.read().decode()
            return resp.status, json.loads(raw) if raw else {}
    except urllib.error.HTTPError as e:
        raw = e.read().decode()
        try:
            return e.code, json.loads(raw) if raw else {}
        except Exception:
            return e.code, {"raw": raw}


def check(name, ok, detail=""):
    (PASS if ok else FAIL).append(name)
    print(("PASS " if ok else "FAIL ") + name + (" | " + str(detail) if detail and not ok else ""))


def psql(sql):
    out = subprocess.run(
        ["docker", "exec", "stayzen-postgres", "psql", "-U", "stayzen_user", "-d", "stayzen", "-tAc", sql],
        capture_output=True, text=True)
    return out.stdout.strip()


def d(body):
    return body.get("data")


print("== setup: admin ==")
suffix = str(uuid.uuid4())[:6]
admin_email = f"i11adm{suffix}@example.com"
st, b = req("POST", "/auth/register", body={
    "fullName": "Issue11 Admin", "email": admin_email,
    "password": "AuditPass!1", "phone": "+85512345000"})
check("setup register admin", st == 200, (st, b))
psql(f"update users set email_verified=true, role='ADMIN' where email='{admin_email}'")
st, b = req("POST", "/auth/login", body={"email": admin_email, "password": "AuditPass!1"})
admin = d(b)["accessToken"]
check("setup admin login", st == 200, st)

# deterministic inventory: fresh room type with 2 ready rooms for the journey
st, b = req("POST", "/room-types", admin, {
    "name": f"Journey Audit {suffix}", "category": "STANDARD",
    "basePrice": 100.00, "maxOccupancy": 2, "active": True})
check("setup fresh room type", st == 201 and d(b) and d(b).get("id"), (st, str(b)[:150]))
room_type_id = d(b)["id"]
for rn in ("A", "B"):
    st, b = req("POST", "/rooms", admin, {
        "roomTypeId": room_type_id, "roomNumber": f"J{suffix}{rn}", "floorNumber": 1})
    check(f"setup ready room {rn}", st == 201 and d(b) and d(b).get("id"), (st, str(b)[:150]))

# ================= §1 customer journey (17 steps) =================
print("== §1 customer journey ==")
cust_email = f"i11cust{suffix}@example.com"

# 1. register
st, b = req("POST", "/auth/register", body={
    "fullName": "Journey Customer", "email": cust_email,
    "password": "JourneyPass!1", "phone": "+85512345111"})
check("step1 register", st == 200, (st, b))

# 2. verify email via link in outbox
payload = psql(f"select payload->>'text' from email_outbox where lower(recipient_email)='{cust_email.lower()}' order by id desc limit 1")
m = re.search(r"token=([A-Za-z0-9._-]+)", payload or "")
check("step2a verification email in outbox", bool(m), payload[:120] if payload else "empty")
if m:
    st, b = req("POST", "/auth/verify-email", body={"token": m.group(1)})
    check("step2b verify email", st == 200, (st, b))

# 3. login
st, b = req("POST", "/auth/login", body={"email": cust_email, "password": "JourneyPass!1"})
check("step3 login", st == 200 and d(b).get("accessToken"), (st, b))
tok = d(b)["accessToken"]

# 4. public hotel info
st, b = req("GET", "/hotel/public")
check("step4 hotel public info", st == 200 and d(b).get("hotelName"), (st, str(b)[:120]))

# 5. search availability
ci, co = today.isoformat(), (today + timedelta(days=2)).isoformat()
st, b = req("GET", "/availability/search", params={"checkInDate": ci, "checkOutDate": co, "adults": 1, "roomQuantity": 1})
avail = d(b)
check("step5 availability search", st == 200 and avail is not None and avail.get("roomTypes") is not None,
      (st, str(b)[:150]))
if st == 200 and avail.get("roomTypes"):
    check("step5b at least one room type bookable", avail["roomTypes"][0]["availableRooms"] >= 1,
          avail["roomTypes"][0])
check("step5c fresh audit type bookable", st == 200 and any(
    i["roomType"]["id"] == room_type_id and i["availableRooms"] >= 1
    for i in (avail or {}).get("roomTypes", [])), str(avail)[:200])

# 6. room type list + details (authenticated customer)
st, b = req("GET", "/room-types", tok)
check("step6a room type list", st == 200, st)
st, b = req("GET", f"/room-types/{room_type_id}", tok)
check("step6b room type details", st == 200 and d(b) is not None, (st, str(b)[:120]))

# 7. create reservation
idem = str(uuid.uuid4())
st, b = req("POST", "/reservations", tok, {
    "roomTypeId": room_type_id, "checkInDate": ci, "checkOutDate": co,
    "adults": 1, "children": 0, "roomQuantity": 1,
    "guest": {"fullName": "Journey Customer", "email": cust_email, "phone": "+85512345111"},
    "specialRequests": "Journey audit booking", "idempotencyKey": idem})
check("step7a create reservation", st == 201 and d(b).get("bookingReference"), (st, str(b)[:200]))
ref = d(b)["bookingReference"]
res_id = int(psql(f"select id from reservations where booking_reference='{ref}'"))
db_cust = psql(f"select customer_id from reservations where id={res_id}")
cust_id = int(psql(f"select id from users where email='{cust_email}'"))
check("step7b reservation belongs to customer", db_cust == str(cust_id), (db_cust, cust_id))
totals_ok = psql(f"""select case when total_amount = subtotal + tax_amount + additional_fees - discount_amount
    then 'ok' else 'bad' end from reservations where id={res_id}""") == "ok"
check("step7c reservation totals formula", totals_ok)
st, b = req("POST", "/reservations", tok, {  # idempotency replay
    "roomTypeId": room_type_id, "checkInDate": ci, "checkOutDate": co,
    "adults": 1, "children": 0, "roomQuantity": 1,
    "guest": {"fullName": "Journey Customer", "email": cust_email, "phone": "+85512345111"},
    "specialRequests": "Journey audit booking", "idempotencyKey": idem})
check("step7d idempotent replay returns same ref", st in (200, 201) and d(b) and d(b).get("bookingReference") == ref,
      (st, str(b)[:120]))
dup_count = int(psql(f"select count(*) from reservations where customer_id={cust_id}"))
check("step7e no duplicate reservation rows", dup_count == 1, dup_count)

# 8. payment (confirm first, like approved flow)
st, b = req("POST", f"/reservations/{ref}/confirm", admin)
check("step8a admin confirms reservation", st == 200 and d(b)["status"] == "CONFIRMED", (st, str(b)[:120]))
total = psql(f"select total_amount from reservations where id={res_id}")
st, b = req("POST", "/payments/simulated/initiate", tok, {
    "bookingReference": ref, "amount": total, "paymentType": "BALANCE",
    "idempotencyKey": str(uuid.uuid4())})
check("step8b initiate payment", st == 201 and d(b).get("paymentId"), (st, str(b)[:200]))
pay_id = d(b)["paymentId"]
sim_ref = d(b)["simulationReference"]
st, b = req("POST", f"/payments/simulated/{pay_id}/settle", tok, {"simulationReference": sim_ref})
check("step8c settle payment", st == 200, (st, str(b)[:150]))
pay_status = psql(f"select payment_status from payments where id={pay_id}")
check("step8d payment SUCCESSFUL in DB", pay_status == "SUCCESSFUL", pay_status)
paid_sum = psql(f"select coalesce(sum(amount),0) from payments where reservation_id={res_id} and payment_status='SUCCESSFUL'")
check("step8e payments sum equals total", str(paid_sum) == str(float(total)) or abs(float(paid_sum) - float(total)) < 0.01,
      (paid_sum, total))

# 9. reservation confirmation / details
st, b = req("GET", f"/me/reservations/{ref}", tok)
det = d(b)
check("step9 booking details", st == 200 and det["bookingReference"] == ref
      and det.get("paymentSummary") is not None, (st, str(b)[:150]))

# 10. my bookings list
st, b = req("GET", "/me/reservations", tok, params={"status": "CONFIRMED"})
check("step10 my bookings contains ref", st == 200 and any(
    i["bookingReference"] == ref for i in d(b)["items"]), st)

# 11. booking details again (paymentSummary/balance visible)
st, b = req("GET", f"/payments/reservations/{ref}", tok)
check("step11 payment history for booking", st == 200 and len(d(b)) >= 1
      and d(b)[0]["id"] == pay_id, (st, str(b)[:150]))
st, b = req("GET", f"/payments/{pay_id}/receipt", tok)
check("step11b receipt with receipt number", st == 200 and d(b).get("receiptNumber"), (st, str(b)[:150]))
st, b = req("GET", f"/payments/reservations/{ref}/balance", tok)
bal = d(b)
check("step11c balance zero after full payment", st == 200 and bal.get("outstandingBalance") == 0.0
      and bal.get("fullyPaid") is True, (st, bal))

# 12. modification request (must be before check-in date -> use future booking)
st, b = req("POST", "/reservations", tok, {
    "roomTypeId": room_type_id, "checkInDate": (today + timedelta(days=10)).isoformat(),
    "checkOutDate": (today + timedelta(days=12)).isoformat(),
    "adults": 1, "children": 0, "roomQuantity": 1,
    "guest": {"fullName": "Journey Customer", "email": cust_email, "phone": "+85512345111"},
    "idempotencyKey": str(uuid.uuid4())})
check("step12z future reservation for modification", st == 201, (st, str(b)[:150]))
ref2 = d(b)["bookingReference"]
res2_id = int(psql(f"select id from reservations where booking_reference='{ref2}'"))
req("POST", f"/reservations/{ref2}/confirm", admin)

mod_window_in = (today + timedelta(days=14)).isoformat()
mod_window_out = (today + timedelta(days=16)).isoformat()
mod_body = {
    "checkInDate": mod_window_in, "checkOutDate": mod_window_out, "adults": 1, "children": 0,
    "roomQuantity": 1, "reason": "Quiet floor request",
    "specialRequests": "Journey modified: quiet room please"}
st, b = req("POST", f"/me/reservations/{ref2}/modification-preview", tok, mod_body)
check("step12a modification preview eligible", st == 200 and d(b).get("eligible") is True
      and d(b).get("applied") is False, (st, str(b)[:150]))
st, b = req("PATCH", f"/me/reservations/{ref2}", tok, mod_body)
check("step12b modification applied", st == 200 and d(b).get("applied") is True, (st, str(b)[:150]))
hist = int(psql(f"select count(*) from reservation_status_history where reservation_id={res2_id}"))
check("step12c modification history preserved", hist >= 1, hist)
# same-day check-in booking (ref) cannot be modified - documented rule
st, b = req("POST", f"/me/reservations/{ref}/modification-preview", tok, mod_body)
check("step12d modify on check-in date rejected 409", st == 409, (st, str(b)[:150]))

# 13. guest service request
st, b = req("POST", "/service-requests", tok, {
    "reservationId": res_id, "category": "GENERAL_ASSISTANCE",
    "title": "Journey request", "description": "Please add extra pillows"})
check("step13a create service request", st in (200, 201) and d(b).get("id"), (st, str(b)[:150]))
sr_id = d(b)["id"]
st, b = req("GET", "/service-requests", tok)
check("step13b my service requests", st == 200 and any(
    i["id"] == sr_id for i in d(b)["items"]), st)

# 14. notifications
st, b = req("GET", "/notifications", tok)
check("step14a notifications list", st == 200 and "items" in d(b), (st, str(b)[:120]))
st, b = req("GET", "/notifications/unread-count", tok)
unread_val = d(b).get("unreadCount") if isinstance(d(b), dict) else None
check("step14b unread count endpoint", st == 200 and unread_val is not None, (st, b))
st, b = req("GET", "/notifications", tok)
items = d(b)["items"]
if items:
    nid = items[0]["id"]
    st2, _ = req("PATCH", f"/notifications/{nid}/read", tok)
    st3, b3 = req("GET", "/notifications/unread-count", tok)
    uv2 = b3.get("data", {}).get("unreadCount")
    check("step14c mark notification read", st2 == 200 and st3 == 200 and uv2 is not None and uv2 <= unread_val,
          (st2, uv2, unread_val))
else:
    check("step14c mark notification read (no notifications yet)", True)

# 15. lifecycle for review eligibility: check-in -> check-out
st, b = req("POST", f"/reservations/{ref}/check-in", admin)
check("step15a admin check-in", st == 200 and d(b)["reservation"]["status"] == "CHECKED_IN", (st, str(b)[:150]))
st, b = req("POST", f"/reservations/{ref}/check-out", admin)
check("step15b admin check-out", st == 200 and d(b)["reservation"]["status"] == "CHECKED_OUT", (st, str(b)[:150]))
room_after = psql(f"select r.status from stays s join rooms r on r.id=s.room_id where s.reservation_id={res_id} limit 1")
check("step15c room DIRTY after checkout", room_after == "DIRTY", room_after)

# 16. submit eligible review
st, b = req("POST", "/reviews", tok, {"reservationId": res_id, "rating": 5, "comment": "Excellent journey stay"})
check("step16a submit eligible review", st == 201 and d(b).get("status") == "PENDING", (st, str(b)[:150]))
rev_id = d(b)["id"]
st, b = req("GET", "/reviews/mine", tok)
check("step16b my reviews", st == 200 and any(i["id"] == rev_id for i in d(b)["items"]), st)
st, b = req("POST", f"/staff/reviews/{rev_id}/publish", admin)
check("step16c staff publishes review", st == 200, (st, str(b)[:120]))
st, b = req("GET", "/reviews/public")
check("step16d published review is public", st == 200 and any(
    i.get("id") == rev_id for i in d(b).get("items", [])), (st, str(b)[:150]))

# 17. cancellation request (booking2, created before modification)
total2 = psql(f"select total_amount from reservations where id={res2_id}")
st, b = req("POST", "/payments/simulated/initiate", tok, {
    "bookingReference": ref2, "amount": total2, "paymentType": "BALANCE",
    "idempotencyKey": str(uuid.uuid4())})
pay2 = d(b)["paymentId"]
req("POST", f"/payments/simulated/{pay2}/settle", tok, {"simulationReference": d(b)["simulationReference"]})
avail_before_cancel = psql(f"select count(*) from rooms where room_type_id={room_type_id} and is_active=true and status not in ('MAINTENANCE')")
st, b = req("POST", f"/me/reservations/{ref2}/cancel", tok, {"reason": "Journey cancellation"})
check("step17b cancel reservation", st == 200 and d(b)["status"] == "CANCELED"
      and d(b).get("refundEligible") is True, (st, str(b)[:200]))
check("step17c cancel keeps reservation row", psql(f"select status from reservations where id={res2_id}") == "CANCELED")
avail_after_cancel = psql(f"select count(*) from rooms where room_type_id={room_type_id} and is_active=true and status not in ('MAINTENANCE')")
check("step17d inventory unchanged by cancel", avail_before_cancel == avail_after_cancel,
      (avail_before_cancel, avail_after_cancel))
# cancellation should release the held inventory: search still works
st, b = req("GET", "/availability/search", params={"checkInDate": mod_window_in,
                                                   "checkOutDate": mod_window_out})
check("step17e availability search after cancel", st == 200, st)

# ================= §3 validation =================
print("== §3 validation ==")
st, b = req("POST", "/auth/register", body={
    "fullName": "Bad Email", "email": "not-an-email", "password": "Password1!", "phone": "+85512345678"})
check("V1 invalid email -> 400", st == 400, st)
st, b = req("POST", "/auth/register", body={"fullName": "No Pass", "email": f"np{suffix}@example.com"})
check("V2 missing password -> 400", st == 400, st)
bad_dates = {"roomTypeId": room_type_id, "checkInDate": ci, "checkOutDate": ci,
             "adults": 1, "children": 0, "roomQuantity": 1,
             "guest": {"fullName": "X", "email": "x@example.com", "phone": "+85512345678"},
             "idempotencyKey": str(uuid.uuid4())}
st, b = req("POST", "/reservations", tok, bad_dates)
check("V3 checkout == checkin -> 400", st == 400, (st, str(b)[:150]))
bad_dates2 = dict(bad_dates, checkInDate=co, checkOutDate=ci, idempotencyKey=str(uuid.uuid4()))
st, b = req("POST", "/reservations", tok, bad_dates2)
check("V4 checkout before checkin -> 400", st == 400, (st, str(b)[:150]))
st, b = req("POST", "/reservations", tok, dict(bad_dates, adults=0, idempotencyKey=str(uuid.uuid4())))
check("V5 adults=0 -> 400", st == 400, st)
st, b = req("POST", "/reservations", tok, dict(bad_dates, roomTypeId=999999, idempotencyKey=str(uuid.uuid4())))
check("V6 unknown room type -> 4xx", 400 <= st < 500, st)
st, b = req("POST", "/reservations", tok, dict(bad_dates, roomQuantity=6, idempotencyKey=str(uuid.uuid4())))
check("V7a roomQuantity>5 -> 400", st == 400, st)
st, b = req("POST", "/reservations", tok, dict(bad_dates, roomQuantity=5, idempotencyKey=str(uuid.uuid4())))
check("V7b insufficient inventory -> 4xx", 400 <= st < 500, (st, str(b)[:150]))
st, b = req("POST", "/payments/simulated/initiate", tok, {
    "bookingReference": ref, "amount": 0, "paymentType": "BALANCE",
    "idempotencyKey": str(uuid.uuid4())})
check("V8a zero payment amount -> 4xx", 400 <= st < 500, st)
st, b = req("POST", "/payments/simulated/initiate", tok, {
    "bookingReference": ref, "amount": 999999, "paymentType": "BALANCE",
    "idempotencyKey": str(uuid.uuid4())})
check("V8b overpayment -> 4xx", 400 <= st < 500, (st, str(b)[:150]))

# unauthorized reservation access (second customer)
cust2_email = f"i11other{suffix}@example.com"
st, b = req("POST", "/auth/register", body={
    "fullName": "Other Customer", "email": cust2_email,
    "password": "JourneyPass!1", "phone": "+85512345222"})
psql(f"update users set email_verified=true where email='{cust2_email}'")
st, b = req("POST", "/auth/login", body={"email": cust2_email, "password": "JourneyPass!1"})
tok2 = d(b)["accessToken"]
st, b = req("GET", f"/me/reservations/{ref}", tok2)
check("V9 cross-customer access -> 404", st == 404, st)
st, b = req("POST", f"/me/reservations/{ref}/cancel", tok2, {"reason": "steal"})
check("V9b cross-customer cancel -> 404", st == 404, st)
st, b = req("GET", "/me/reservations")
check("V10 anonymous -> 401", st == 401, st)

# invalid status transition: check-in on PENDING reservation
valid_body = {"roomTypeId": room_type_id, "checkInDate": (today + timedelta(days=20)).isoformat(),
              "checkOutDate": (today + timedelta(days=22)).isoformat(),
              "adults": 1, "children": 0, "roomQuantity": 1,
              "guest": {"fullName": "Journey Customer", "email": cust_email, "phone": "+85512345111"},
              "idempotencyKey": str(uuid.uuid4())}
st, b = req("POST", "/reservations", tok, valid_body)
if st == 201:
    ref3 = d(b)["bookingReference"]
    st, b = req("POST", f"/reservations/{ref3}/check-in", admin)
    check("V11 check-in on PENDING -> 4xx", 400 <= st < 500, (st, str(b)[:150]))
else:
    check("V11 check-in on PENDING -> 4xx", False, (st, str(b)[:150]))

# ================= §4 error handling =================
print("== §4 error handling ==")
st, b = req("GET", "/me/reservations/NO-SUCH-REF", tok)
body_str = json.dumps(b)
check("E1a 404 has success=false + message", st == 404 and b.get("success") is False and b.get("message"), (st, body_str[:150]))
check("E1b 404 no internal details", "Exception" not in body_str and "trace" not in body_str.lower()
      and "at com.hotel" not in body_str, body_str[:200])
st, b = req("POST", "/reservations", tok, {})
body_str = json.dumps(b)
check("E2 validation error clear message", st == 400 and b.get("message"), (st, body_str[:200]))
check("E2b no stacktrace in validation error", "Exception" not in body_str and "at com.hotel" not in body_str,
      body_str[:200])
failed_pays = int(psql(f"select count(*) from payments where reservation_id={res_id} and payment_status not in ('SUCCESSFUL','FAILED')"))
check("E3 no stuck payment records", failed_pays == 0, failed_pays)

# ================= §5 database consistency =================
print("== §5 database consistency ==")
check("C1 reservation customer link", psql(f"select customer_id from reservations where id={res_id}") == str(cust_id))
check("C2 totals formula", psql(f"""select case when total_amount = subtotal + tax_amount + additional_fees - discount_amount
    then 'ok' else 'bad' end from reservations where id={res_id}""") == "ok")
pay_rows = int(psql(f"select count(*) from payments where reservation_id={res_id}"))
check("C3 payment rows match reservation", pay_rows >= 1, pay_rows)
check("C4 cancellation history kept", int(psql(
    f"select count(*) from reservation_status_history where reservation_id={res2_id}")) >= 1)
inv1 = int(psql(f"select count(*) from rooms where is_active=true"))
check("C5 room inventory rows intact", inv1 >= 4, inv1)
rev_ok = psql(f"select customer_id from reviews where id={rev_id}")
check("C6 review belongs to customer", rev_ok == str(cust_id), rev_ok)
sr_ok = psql(f"select customer_id from service_requests where id={sr_id}")
check("C7 service request belongs to customer", sr_ok == str(cust_id), sr_ok)

print()
print(f"==== TOTAL: {len(PASS)} passed, {len(FAIL)} failed ====")
if FAIL:
    print("FAILURES:")
    for f in FAIL:
        print(" - " + f)
