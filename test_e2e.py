"""End-to-end test. Start the four services first, then: python test_e2e.py"""
import base64, datetime, json, random, urllib.error, urllib.request, uuid

def call(method, url, body=None, headers=None, user=None):
    h = {"Content-Type": "application/json", **(headers or {})}
    if user:
        h["Authorization"] = "Basic " + base64.b64encode(f"{user}:{user}".encode()).decode()
    data = json.dumps(body).encode() if body is not None else None
    try:
        with urllib.request.urlopen(urllib.request.Request(url, data, h, method=method), timeout=30) as r:
            return r.status, json.loads(r.read() or "null")
    except urllib.error.HTTPError as e:
        raw = e.read()
        try:
            return e.code, json.loads(raw)
        except ValueError:
            return e.code, None

def check(name, ok, info=""):
    print("PASS" if ok else "FAIL", name, "" if ok else info)
    if not ok:
        raise SystemExit(1)

PAY, HOTEL, VOL, API = (f"http://localhost:{p}" for p in (8081, 8082, 8083, 8080))
tag = str(random.randint(1000, 999999))
flight, account, city = "TU" + tag, "C" + tag, "Paris" + tag
start = datetime.date.today() + datetime.timedelta(days=30)

s, r = call("POST", VOL + "/vols", dict(numero=flight, siegesDispo=10, origine="Tunis",
            destination=city, dateDepart=str(start), prix=300))
check("create flight", s == 201, r)
s, room = call("POST", HOTEL + "/chambres", dict(type="DOUBLE", capacite=2, nombreDispo=5,
               hotel="Demo Hotel", ville=city, prix=100))
check("create room", s == 201, room)
s, r = call("POST", PAY + "/comptes", dict(numero=account, solde=1000, proprietaire="alice"))
check("create account", s == 201, r)

def state():
    return (call("GET", f"{VOL}/vols/{flight}")[1]["siegesDispo"],
            call("GET", f"{HOTEL}/chambres/{room['id']}")[1]["nombreDispo"],
            call("GET", f"{PAY}/comptes/{account}")[1]["solde"])

s, offers = call("GET", f"{API}/api/v1/offers?destination={city}&nights=2")
check("search finds the offer at 500", s == 200 and len(offers) == 1 and offers[0]["total"] == 500, offers)

trip = dict(flight=flight, roomId=room["id"], account=account, travelers=1,
            checkIn=str(start), checkOut=str(start + datetime.timedelta(days=2)))
def book(body, key, user="alice"):
    return call("POST", API + "/api/v1/bookings", body, {"Idempotency-Key": key}, user)

check("no login -> 401", call("GET", API + "/api/v1/bookings")[0] == 401)
s, r = book(dict(trip, checkOut=str(start)), str(uuid.uuid4()))
check("bad dates -> 400", s == 400, (s, r))
before = state()
key = str(uuid.uuid4())
s, b = book(trip, key)
check("booking confirmed", s == 201 and b["status"] == "CONFIRMED" and b["totalAmount"] == 500, (s, b))
after = state()
check("seat, room and money taken", after == (9, 4, 500), after)
s, again = book(trip, key)
check("same key has no second effect", again["id"] == b["id"] and state() == after, again)
check("same key, other data -> 409", book(dict(trip, travelers=2), key)[0] == 409)
check("other customer cannot see it",
      call("GET", f"{API}/api/v1/bookings/{b['id']}", user="bob")[0] == 404)
s, f = book(trip, str(uuid.uuid4()), "bob")
check("cannot pay with another user's account", f["status"] == "FAILED" and state() == after, f)
s, f = book(dict(trip, roomId=999999999), str(uuid.uuid4()))
check("unknown room releases the seat", f["status"] == "FAILED" and state() == after, f)
s, f = book(dict(trip, checkOut=str(start + datetime.timedelta(days=20))), str(uuid.uuid4()))
check("insufficient funds releases everything", f["status"] == "FAILED" and state() == after, f)
cancel = f"{API}/api/v1/bookings/{b['id']}/cancellation"
s, c = call("POST", cancel, user="alice")
check("cancel refunds and releases", c["status"] == "CANCELLED" and state() == before, (c, state()))
call("POST", cancel, user="alice")
check("second cancel has no effect", state() == before)
print("ALL TESTS PASSED")
