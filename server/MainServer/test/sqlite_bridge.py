# MySQL 흉내용 테스트 다리: Java 가짜 JDBC → (JSON 줄) → SQLite. 서버 API 통합 테스트 전용.
import sys, json, sqlite3, re, datetime
DB = sys.argv[1]
conns = {}
def field(x, *args):
    try: return args.index(x) + 1
    except ValueError: return 0
def get(cid):
    if cid not in conns:
        c = sqlite3.connect(DB, isolation_level=None, check_same_thread=False)
        c.execute("PRAGMA foreign_keys=ON"); c.create_function("FIELD", -1, field)
        conns[cid] = c
    return conns[cid]
def tr(sql):
    s = sql
    s = re.sub(r"\)\s*DEFAULT CHARSET=\w+", ")", s)
    s = re.sub(r",\s*INDEX\s+\w+\s*\([^)]*\)", "", s)
    s = re.sub(r"ON DUPLICATE KEY UPDATE", "ON CONFLICT DO UPDATE SET", s)
    s = re.sub(r"VALUES\((\w+)\)", r"excluded.\1", s)
    if not s.lstrip().upper().startswith("CREATE"):
        s = s.replace("CURRENT_TIMESTAMP", "datetime('now','localtime')")
    s = re.sub(r"\bTRUE\b", "1", s); s = re.sub(r"\bFALSE\b", "0", s)
    return s
for line in sys.stdin:
    req = json.loads(line); cid = req["conn"]; op = req["op"]
    try:
        c = get(cid)
        if op == "begin": c.execute("BEGIN"); out = {"ok": 1}
        elif op == "commit": c.execute("COMMIT") if c.in_transaction else None; out = {"ok": 1}
        elif op == "rollback": c.execute("ROLLBACK") if c.in_transaction else None; out = {"ok": 1}
        elif op == "close":
            if cid in conns: conns.pop(cid).close()
            out = {"ok": 1}
        else:
            cur = c.execute(tr(req["sql"]), req.get("params", []))
            if cur.description:
                out = {"cols": [d[0] for d in cur.description], "rows": cur.fetchall()}
            else:
                out = {"count": cur.rowcount}
    except Exception as e:
        msg = str(e); code = 1146 if "no such table" in msg else (1062 if "UNIQUE" in msg else 1064)
        out = {"error": msg, "code": code}
    sys.stdout.write(json.dumps(out, ensure_ascii=False) + "\n"); sys.stdout.flush()
