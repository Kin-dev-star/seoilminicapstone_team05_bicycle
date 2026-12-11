import com.example.bicyclesafety.data.*;
import org.json.*;
import java.net.URLEncoder;
/** 앱의 실제 ApiClient·JsonCodec 으로 통합 서버와 주고받기 (Server*Repository 와 같은 호출) */
public class AppContractTest {
    static int ok = 0;
    static void check(String n, boolean c) { if (!c) { System.out.println("FAIL: " + n); System.exit(1); } ok++; System.out.println("  ✓ " + n); }
    public static void main(String[] a) throws Exception {
        String s = "tokenC-zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz";
        // 제보: ServerReportRepository.create / list / get 과 같은 호출
        HazardReport draft = new HazardReport("", "[낙하물] 앱 계약", "앱에서 보낸 제보", "서울역", 37.5547, 126.9707, "", 0);
        HazardReport made = JsonCodec.report(ApiClient.request("POST", "/api/reports", JsonCodec.report(draft), s).getJSONObject("item"));
        check("제보 등록 → 앱 모델로 읽힘", !made.id.isEmpty() && made.title.equals("[낙하물] 앱 계약") && made.authorNickname.equals("앱계약테스트") && made.createdAt > 0 && Math.abs(made.latitude - 37.5547) < 1e-9);
        JSONArray items = ApiClient.request("GET", "/api/reports?page=0&size=20", null, "").optJSONArray("items");
        check("제보 목록(로그인 없이) → 앱 모델", items.length() >= 1 && JsonCodec.report(items.optJSONObject(0)).id.equals(made.id));
        HazardReport one = JsonCodec.report(ApiClient.request("GET", "/api/reports?id=" + URLEncoder.encode(made.id, "UTF-8"), null, "").getJSONObject("item"));
        check("제보 상세 ?id= → 앱 모델", one.content.equals("앱에서 보낸 제보") && one.placeName.equals("서울역"));
        // 주행기록: ServerRideRecordRepository
        RideRecord r = new RideRecord("", 1797000000000L, 1797000900000L, 3120, 900, "면목동", "서일대", 0, true, 2);
        RideRecord saved = JsonCodec.ride(ApiClient.request("POST", "/api/rides", JsonCodec.ride(r), s).getJSONObject("item"));
        check("주행 등록 → 앱 모델", !saved.id.isEmpty() && saved.distanceMeters == 3120 && saved.arrived && saved.routeMode == 0 && saved.hazardZonesPassed == 2);
        JSONArray rides = ApiClient.request("GET", "/api/rides?limit=200", null, s).optJSONArray("items");
        RideRecord back = JsonCodec.ride(rides.optJSONObject(0));
        check("주행 목록 → 앱 모델 (값 그대로)", rides.length() == 1 && back.startedAt == 1797000000000L && back.durationSeconds == 900 && back.destinationName.equals("서일대"));
        // 즐겨찾기: ServerFavoriteRepository
        FavoritePlace home = new FavoritePlace("", FavoritePlace.TYPE_HOME, "집", "면목동 집", "서울 중랑구", 37.58, 127.08);
        FavoritePlace h = JsonCodec.favorite(ApiClient.request("POST", "/api/favorites", JsonCodec.favorite(home), s).getJSONObject("item"));
        check("즐겨찾기 저장 → 앱 모델", !h.id.isEmpty() && h.type.equals(FavoritePlace.TYPE_HOME) && h.placeName.equals("면목동 집"));
        JSONArray favs = ApiClient.request("GET", "/api/favorites", null, s).optJSONArray("items");
        check("즐겨찾기 목록 → 앱 모델", favs.length() == 1 && JsonCodec.favorite(favs.optJSONObject(0)).id.equals(h.id));
        ApiClient.request("DELETE", "/api/favorites?id=" + URLEncoder.encode(h.id, "UTF-8"), null, s);
        check("즐겨찾기 삭제 (앱 호출 그대로)", ApiClient.request("GET", "/api/favorites", null, s).optJSONArray("items").length() == 0);
        // 오류는 ApiException + 한국어 문장 (앱 화면에 그대로 뜸)
        try { ApiClient.request("POST", "/api/reports", JsonCodec.report(draft), ""); check("로그인 없이 등록은 실패해야", false); }
        catch (ApiClient.ApiException e) { check("로그인 없이 등록 → 401", e.status == 401); }
        try { ApiClient.request("GET", "/api/rides?limit=10", null, ""); check("로그인 없이 기록 조회는 실패해야", false); }
        catch (ApiClient.ApiException e) { System.out.println("    status=" + e.status + " msg=" + e.getMessage()); check("로그인 없이 기록 조회 → 401 + 서버의 한국어 안내", e.status == 401 && e.getMessage().contains("로그인")); }
        System.out.println("PASS: " + ok + "개 (앱 ApiClient·JsonCodec ↔ 통합 서버)");
    }
}
