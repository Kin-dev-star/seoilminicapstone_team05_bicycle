package fake;
import java.io.*; import java.lang.reflect.*; import java.nio.charset.StandardCharsets; import java.sql.*; import java.util.*; import java.util.concurrent.atomic.AtomicInteger; import java.util.logging.Logger;
/** 테스트 전용 가짜 JDBC: SQL을 sqlite_bridge.py 로 보냄. URL = jdbc:pysqlite:/path/to.db */
public class PyDriver implements Driver {
    static { try { DriverManager.registerDriver(new PyDriver()); } catch (SQLException e) { throw new RuntimeException(e); } }
    static Process proc; static BufferedWriter w; static BufferedReader r; static final AtomicInteger IDS = new AtomicInteger();
    static synchronized Map<String,Object> call(Map<String,Object> req) throws SQLException {
        try {
            w.write(toJson(req)); w.write("\n"); w.flush();
            String line = r.readLine();
            Object o = com.server.api.MiniJson.parse(line);
            @SuppressWarnings("unchecked") Map<String,Object> m = (Map<String,Object>) o;
            if (m.containsKey("error")) throw new SQLException((String)m.get("error"), "HY000", ((Number)m.get("code")).intValue());
            return m;
        } catch (IOException e) { throw new SQLException(e); }
    }
    static String toJson(Object v){ return com.server.api.MiniJson.stringify(v); }
    public Connection connect(String url, Properties info) throws SQLException {
        if (!acceptsURL(url)) return null;
        synchronized (PyDriver.class) { if (proc == null) try {
            proc = new ProcessBuilder("python3", System.getProperty("bridge"), url.substring("jdbc:pysqlite:".length())).redirectErrorStream(false).start();
            w = new BufferedWriter(new OutputStreamWriter(proc.getOutputStream(), StandardCharsets.UTF_8));
            r = new BufferedReader(new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8));
        } catch (IOException e) { throw new SQLException(e); } }
        int id = IDS.incrementAndGet();
        boolean[] auto = {true}; boolean[] closed = {false};
        return (Connection) Proxy.newProxyInstance(PyDriver.class.getClassLoader(), new Class[]{Connection.class}, (p, m, a) -> {
            switch (m.getName()) {
                case "createStatement": return stmt(id, null);
                case "prepareStatement": return stmt(id, (String) a[0]);
                case "getAutoCommit": return auto[0];
                case "setAutoCommit": { boolean v=(Boolean)a[0]; if (auto[0] && !v) op(id,"begin"); if (!auto[0] && v) op(id,"commit"); auto[0]=v; return null; }
                case "commit": op(id,"commit"); if (!auto[0]) op(id,"begin"); return null;
                case "rollback": op(id,"rollback"); if (!auto[0]) op(id,"begin"); return null;
                case "close": if (!closed[0]) { if (!auto[0]) op(id,"rollback"); op(id,"close"); closed[0]=true; } return null;
                case "isClosed": return closed[0];
                case "isValid": return !closed[0];
                case "hashCode": return id; case "equals": return p == a[0]; case "toString": return "PyConn" + id;
                default: throw new SQLFeatureNotSupportedException(m.getName());
            }
        });
    }
    static void op(int id, String op) throws SQLException { Map<String,Object> q=new LinkedHashMap<>(); q.put("conn",id); q.put("op",op); call(q); }
    static Object stmt(int conn, String sql) {
        List<Object> params = new ArrayList<>();
        Class<?> iface = sql == null ? Statement.class : PreparedStatement.class;
        return Proxy.newProxyInstance(PyDriver.class.getClassLoader(), new Class[]{iface}, (p, m, a) -> {
            String n = m.getName();
            if (n.startsWith("set") && a != null && a.length >= 2 && a[0] instanceof Integer) {
                int i = (Integer) a[0]; while (params.size() < i) params.add(null);
                Object v = n.equals("setNull") ? null : a[1];
                if (v instanceof Timestamp) v = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format((Timestamp) v);
                if (v instanceof Boolean) v = ((Boolean) v) ? 1L : 0L;
                params.set(i - 1, v); return null;
            }
            switch (n) {
                case "executeUpdate": case "executeQuery": case "execute": {
                    Map<String,Object> q = new LinkedHashMap<>(); q.put("conn", conn); q.put("op","exec");
                    q.put("sql", sql != null ? sql : (String) a[0]); q.put("params", new ArrayList<>(params));
                    Map<String,Object> res = call(q);
                    if (n.equals("executeQuery")) return rs(res);
                    if (n.equals("execute")) return res.containsKey("cols");
                    return ((Number) res.getOrDefault("count", 0L)).intValue();
                }
                case "close": return null; case "isClosed": return false;
                case "hashCode": return System.identityHashCode(p); case "equals": return p == a[0]; case "toString": return "PyStmt";
                default: throw new SQLFeatureNotSupportedException(n);
            }
        });
    }
    @SuppressWarnings("unchecked")
    static ResultSet rs(Map<String,Object> res) {
        List<Object> cols = (List<Object>) res.get("cols"); List<Object> rows = (List<Object>) res.get("rows");
        int[] cur = {-1}; boolean[] wasNull = {false};
        return (ResultSet) Proxy.newProxyInstance(PyDriver.class.getClassLoader(), new Class[]{ResultSet.class}, (p, m, a) -> {
            String n = m.getName();
            if (n.equals("next")) return ++cur[0] < rows.size();
            if (n.equals("close")) return null; if (n.equals("wasNull")) return wasNull[0];
            if (n.equals("hashCode")) return System.identityHashCode(p); if (n.equals("equals")) return p == a[0]; if (n.equals("toString")) return "PyRS";
            if (n.startsWith("get") && a != null && a.length == 1) {
                int idx = a[0] instanceof Integer ? (Integer) a[0] - 1 : cols.indexOf(a[0]);
                if (idx < 0) throw new SQLException("열 없음: " + a[0]);
                Object v = ((List<Object>) rows.get(cur[0])).get(idx); wasNull[0] = v == null;
                switch (n) {
                    case "getString": return v == null ? null : String.valueOf(v);
                    case "getLong": return v == null ? 0L : ((Number) v).longValue();
                    case "getInt": return v == null ? 0 : ((Number) v).intValue();
                    case "getDouble": return v == null ? 0.0 : ((Number) v).doubleValue();
                    case "getBoolean": return v != null && ((Number) v).longValue() != 0;
                    case "getObject": return v;
                }
            }
            throw new SQLFeatureNotSupportedException(n);
        });
    }
    public boolean acceptsURL(String url) { return url != null && url.startsWith("jdbc:pysqlite:"); }
    public DriverPropertyInfo[] getPropertyInfo(String u, Properties i) { return new DriverPropertyInfo[0]; }
    public int getMajorVersion() { return 1; } public int getMinorVersion() { return 0; } public boolean jdbcCompliant() { return false; }
    public Logger getParentLogger() { return Logger.getGlobal(); }
}
