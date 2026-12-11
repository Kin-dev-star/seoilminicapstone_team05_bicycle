# 서버 API 통합 테스트 (SQLite 흉내 DB). 실제 HTTP 요청으로 앱과 같은 형식을 주고받음.
import json, sqlite3, hashlib, datetime, urllib.request, sys
BASE = "http://127.0.0.1:18099"; import os; DB = os.environ.get("TEST_DB", "test_run/test.db")
ok = 0
def check(name, cond):
    global ok
    if not cond: print("FAIL:", name); sys.exit(1)
    ok += 1; print("  ✓", name)
def req(method, path, body=None, token=None):
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode()
    r = urllib.request.Request(BASE + path, data=data, method=method)
    r.add_header("Content-Type", "application/json; charset=utf-8")
    r.add_header("ngrok-skip-browser-warning", "1")
    if token: r.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(r, timeout=10) as resp: return resp.status, json.loads(resp.read().decode())
    except urllib.error.HTTPError as e: return e.code, json.loads(e.read().decode())
# 테스트 사용자 2명 + 세션 (앱 로그인과 같은 형태로 DB에 직접)
db = sqlite3.connect(DB); exp = (datetime.datetime.now() + datetime.timedelta(days=1)).strftime("%Y-%m-%d %H:%M:%S")
users = {"A": (1000000001, "테스트A", "tokenA-" + "x"*40), "B": (1000000002, "테스트B", "tokenB-" + "y"*40)}
for kid, nick, tok in users.values():
    db.execute("INSERT OR REPLACE INTO kakao_user(kakao_id,nickname) VALUES(?,?)", (kid, nick))
    db.execute("INSERT OR REPLACE INTO user_session(token_hash,kakao_id,expires_at) VALUES(?,?,?)", (hashlib.sha256(tok.encode()).hexdigest(), kid, exp))
db.commit(); TA, TB = users["A"][2], users["B"][2]

print("[제보]")
s, r = req("POST", "/api/reports", {"id":"","title":"[포트홀] 면목동 앞","content":"도로가 파였어요","placeName":"서울 중랑구 면목동 482-8","latitude":37.5862,"longitude":127.0871,"authorNickname":"","createdAt":0}, TA)
check("로그인 없이 등록 → 401", req("POST","/api/reports",{"title":"x","content":"y"})[0] == 401)
check("등록 200 + item", s == 200 and r["ok"] and "item" in r)
it = r["item"]; rid = it["id"]
check("서버가 id(UUID)·작성자·시각 채움", len(rid) == 36 and it["authorNickname"] == "테스트A" and it["createdAt"] > 0)
check("앱 필드 이름·값 그대로 (한글·소수)", it["title"] == "[포트홀] 면목동 앞" and it["placeName"] == "서울 중랑구 면목동 482-8" and abs(it["latitude"]-37.5862) < 1e-9)
s, r = req("POST", "/api/reports", {"id":"","title":"위치 없는 제보","content":"내용","placeName":"","latitude":0,"longitude":0}, TB)
check("위치 없는 제보(0,0) 등록", s == 200 and r["item"]["latitude"] == 0)
check("제목 비면 400", req("POST","/api/reports",{"title":" ","content":"y"},TA)[0] == 400)
s, r = req("GET", "/api/reports?page=0&size=20")
check("목록: 로그인 없이, 최신순 2개", s == 200 and len(r["items"]) == 2 and r["items"][0]["title"] == "위치 없는 제보")
check("목록 항목에 앱 필드 8개", set(r["items"][1]) == {"id","title","content","placeName","latitude","longitude","authorNickname","createdAt"})
check("목록 페이지 나누기 size=1", len(req("GET","/api/reports?page=1&size=1")[1]["items"]) == 1)
s, r = req("GET", "/api/reports?id=" + rid)
check("상세 ?id= → item", s == 200 and r["item"]["id"] == rid and r["item"]["content"] == "도로가 파였어요")
check("없는 id → 404", req("GET","/api/reports?id=nope")[0] == 404)
check("예전 경로 /api/reports/{id} → 404", req("GET","/api/reports/" + rid)[0] == 404)

print("[주행기록]")
ride = {"id":"","startedAt":1796900000000,"endedAt":1796900600000,"distanceMeters":2350,"durationSeconds":600,"originName":"서울역","destinationName":"상계역","routeMode":0,"arrived":True,"hazardZonesPassed":3}
s, r = req("POST", "/api/rides", ride, TA)
check("등록 200 + item(id 생성)", s == 200 and len(r["item"]["id"]) == 36 and r["item"]["routeMode"] == 0 and r["item"]["arrived"] is True and r["item"]["hazardZonesPassed"] == 3)
req("POST", "/api/rides", dict(ride, startedAt=1796990000000, endedAt=1796990100000, routeMode=2, arrived=False), TA)
req("POST", "/api/rides", dict(ride, originName="B의 출발"), TB)
check("로그인 없이 조회 → 401", req("GET","/api/rides?limit=200")[0] == 401)
s, r = req("GET", "/api/rides?limit=200", token=TA)
check("A는 자기 기록 2개만, 최신순", s == 200 and len(r["items"]) == 2 and r["items"][0]["startedAt"] == 1796990000000)
check("B 기록이 A에게 안 보임", all(x["originName"] != "B의 출발" for x in r["items"]))
check("앱 필드 10개·타입", set(r["items"][0]) == {"id","startedAt","endedAt","distanceMeters","durationSeconds","originName","destinationName","routeMode","arrived","hazardZonesPassed"} and r["items"][0]["arrived"] is False)
check("limit=1", len(req("GET","/api/rides?limit=1",token=TA)[1]["items"]) == 1)
check("종료가 시작보다 빠르면 400", req("POST","/api/rides",dict(ride, endedAt=1),TA)[0] == 400)

print("[즐겨찾기]")
fav = {"id":"","type":"HOME","label":"집","placeName":"면목동 아파트","address":"서울 중랑구 면목동","latitude":37.58,"longitude":127.08}
s, r = req("POST", "/api/favorites", fav, TA); home1 = r["item"]["id"]
check("집 등록", s == 200 and r["item"]["type"] == "HOME" and len(home1) == 36)
s, r = req("POST", "/api/favorites", dict(fav, placeName="새 집"), TA)
check("집을 다시 등록하면 덮어씀 (id 유지)", r["item"]["id"] == home1)
s, r = req("POST", "/api/favorites", dict(fav, type="OTHER", label="카페", placeName="마린커피"), TA); cafe = r["item"]["id"]
req("POST", "/api/favorites", dict(fav, type="WORK", label="회사", placeName="서일대"), TA)
s, r = req("GET", "/api/favorites", token=TA)
check("A 목록 3개, 집·회사·기타 순", [x["type"] for x in r["items"]] == ["HOME","WORK","OTHER"] and r["items"][0]["placeName"] == "새 집")
s, r = req("POST", "/api/favorites", dict(fav, id=cafe, type="HOME", placeName="카페를 집으로"), TA)
s2, r2 = req("GET", "/api/favorites", token=TA)
check("기존 항목을 집으로 바꾸면 예전 집 삭제 (집 1개)", s == 200 and [x["type"] for x in r2["items"]].count("HOME") == 1 and len(r2["items"]) == 2)
check("B는 A 즐겨찾기 안 보임", req("GET","/api/favorites",token=TB)[1]["items"] == [])
check("B가 A 항목 수정 → 404", req("POST","/api/favorites",dict(fav,id=cafe),TB)[0] == 404)
check("B가 A 항목 삭제 → 404", req("DELETE","/api/favorites?id="+cafe,token=TB)[0] == 404)
check("위치 없으면 400", req("POST","/api/favorites",dict(fav,latitude=0,longitude=0),TA)[0] == 400)
s, r = req("DELETE", "/api/favorites?id=" + cafe, token=TA)
check("본인 삭제 200", s == 200 and r["ok"])
check("이미 지운 것 다시 삭제 → 404", req("DELETE","/api/favorites?id="+cafe,token=TA)[0] == 404)
check("id 없이 삭제 → 400", req("DELETE","/api/favorites",token=TA)[0] == 400)

print("[회원 탈퇴 연동]")
s, r = req("DELETE", "/api/me", token=TA)
check("A 탈퇴 200", s == 200)
cnt = lambda t: db.execute(f"select count(*) from {t} where kakao_id=?", (users['A'][0],)).fetchone()[0]
check("A의 제보·기록·즐겨찾기·세션·회원 모두 삭제", all(cnt(t) == 0 for t in ["hazard_report","ride_record","favorite_place","user_session","kakao_user"]))
check("B 데이터는 그대로", db.execute("select count(*) from ride_record where kakao_id=?", (users['B'][0],)).fetchone()[0] == 1)
check("탈퇴한 A 토큰 → 401", req("GET","/api/rides",token=TA)[0] == 401)
check("기존 API 정상 (/api/health)", req("GET","/api/health")[1]["ok"] is True)
print(f"PASS: {ok}개")
