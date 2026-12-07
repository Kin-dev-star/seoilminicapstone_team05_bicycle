package com.example.bicyclesafety;

import java.util.ArrayList;
import java.util.List;

/**
 * 안전 우회 경로(출발→우회지점, 우회지점→도착 두 구간을 이어 붙인 경로)가 실제로 갈 만한 길인지 점검합니다.
 * 안드로이드 의존성 없음 (tests/TestRouteSanity.java 로 검사).
 *
 * 2026-12-06: 처음에는 '진단만' 합니다 ({@link #ENFORCE} = false).
 * SafetyRoutePlanner가 걸린 항목을 이유별로 세어 로그에 남기고, 실제 서울 구간으로 확인한 뒤
 * 문제가 실제로 나오는 항목만 거르기로 바꿉니다.
 */
public final class RouteSanity {
    private RouteSanity() { }

    /** true면 문제가 있는 후보를 버림. 지금은 진단만 (실제 경로 확인 후 결정) */
    static final boolean ENFORCE = false;

    // 문제 종류 (로그·진단 표시용 이름)
    public static final String BACKTRACK = "되돌아가기";
    public static final String VIA_FAR = "우회지점 멀리 붙음";
    public static final String SEAM_GAP = "이음매 끊김";
    public static final String UTURN = "유턴 안내";
    public static final String LOOP = "고리";

    /** 되돌아가기: 우회지점 앞뒤 이 길이만큼 비교 */
    static final double BACKTRACK_WINDOW_METERS = 150;
    /** 되돌아가기: 앞뒤 구간의 평균 간격이 이보다 작으면 같은 길로 본 것 */
    static final double BACKTRACK_MEAN_METERS = 20;
    /** 첫 구간 끝(카카오가 붙인 도로 위 지점)과 우회지점 사이 허용 거리 */
    static final double VIA_SNAP_MAX_METERS = 50;
    /** 첫 구간 끝과 둘째 구간 시작 사이 허용 간격 */
    static final double SEAM_GAP_MAX_METERS = 30;
    /** 이음매(우회지점) 근처 이 거리 안의 '유턴' 안내를 문제로 봄 */
    static final double UTURN_NEAR_SEAM_METERS = 100;
    /** 고리: 경로를 이 간격으로 다시 찍어서 비교 */
    static final double LOOP_SAMPLE_METERS = 20;
    /** 고리: 경로상 이만큼 떨어진 두 지점이 */
    static final double LOOP_MIN_ALONG_METERS = 300;
    /** 고리: 이 거리 안으로 다시 만나면 같은 곳을 두 번 지나간 것 */
    static final double LOOP_TOUCH_METERS = 15;

    /**
     * 이어 붙인 경로의 문제 목록 (없으면 빈 목록).
     * @param first 출발 → 우회지점 구간 좌표
     * @param second 우회지점 → 도착 구간 좌표
     * @param viaLat 우회지점 위도 (우리가 만든 좌표)
     * @param viaLng 우회지점 경도
     * @param steps 두 구간의 안내 문구 (null 가능)
     */
    public static List<String> check(List<KakaoRouteRepository.Point> first,
                                     List<KakaoRouteRepository.Point> second,
                                     double viaLat, double viaLng,
                                     List<KakaoRouteRepository.GuideStep> steps) {
        List<String> problems = new ArrayList<>();
        if (first == null || second == null || first.size() < 2 || second.size() < 2) return problems;
        KakaoRouteRepository.Point end = first.get(first.size() - 1);
        KakaoRouteRepository.Point start = second.get(0);

        if (isBacktrack(first, second)) problems.add(BACKTRACK);
        if (SafetyRoutePlanner.meters(end.latitude, end.longitude, viaLat, viaLng) > VIA_SNAP_MAX_METERS) {
            problems.add(VIA_FAR);
        }
        if (SafetyRoutePlanner.meters(end.latitude, end.longitude, start.latitude, start.longitude)
                > SEAM_GAP_MAX_METERS) {
            problems.add(SEAM_GAP);
        }
        if (hasUturnNear(steps, end.latitude, end.longitude)) problems.add(UTURN);
        List<KakaoRouteRepository.Point> merged = new ArrayList<>(first);
        merged.addAll(second);
        if (hasLoop(merged)) problems.add(LOOP);
        return problems;
    }

    /** 첫 구간 끝 150m와 둘째 구간 시작 150m를 10m 간격으로 비교해 평균 간격이 20m 이내면 되돌아가기 */
    static boolean isBacktrack(List<KakaoRouteRepository.Point> first, List<KakaoRouteRepository.Point> second) {
        List<double[]> a = sampleFromEnd(first, 10, BACKTRACK_WINDOW_METERS);
        List<double[]> b = sample(second, 10, BACKTRACK_WINDOW_METERS);
        int n = Math.min(a.size(), b.size());
        if (n < 6) return false; // 시작점 포함 6점 = 50m. 그보다 짧은 구간은 판단하지 않음
        double sum = 0;
        for (int i = 0; i < n; i++) {
            sum += SafetyRoutePlanner.meters(a.get(i)[0], a.get(i)[1], b.get(i)[0], b.get(i)[1]);
        }
        return sum / n <= BACKTRACK_MEAN_METERS;
    }

    static boolean hasUturnNear(List<KakaoRouteRepository.GuideStep> steps, double lat, double lng) {
        if (steps == null) return false;
        for (KakaoRouteRepository.GuideStep step : steps) {
            if (step == null || step.guidance == null || !step.guidance.contains("유턴")) continue;
            if (SafetyRoutePlanner.meters(step.latitude, step.longitude, lat, lng) <= UTURN_NEAR_SEAM_METERS) {
                return true;
            }
        }
        return false;
    }

    /** 경로를 20m 간격으로 다시 찍어, 경로상 300m 이상 떨어진 두 지점이 15m 안으로 만나면 고리 */
    static boolean hasLoop(List<KakaoRouteRepository.Point> path) {
        List<double[]> s = sample(path, LOOP_SAMPLE_METERS, Double.MAX_VALUE);
        int gap = (int) Math.ceil(LOOP_MIN_ALONG_METERS / LOOP_SAMPLE_METERS);
        for (int i = 0; i < s.size(); i++) {
            for (int j = i + gap; j < s.size(); j++) {
                double dLat = Math.abs(s.get(i)[0] - s.get(j)[0]);
                if (dLat > 0.0003) continue; // 약 33m 이상 떨어지면 계산 생략
                if (SafetyRoutePlanner.meters(s.get(i)[0], s.get(i)[1], s.get(j)[0], s.get(j)[1])
                        <= LOOP_TOUCH_METERS) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 시작점부터 step 간격으로 최대 maxLength까지 찍은 좌표 {lat, lng} (시작점 포함) */
    static List<double[]> sample(List<KakaoRouteRepository.Point> path, double step, double maxLength) {
        List<double[]> out = new ArrayList<>();
        if (path == null || path.isEmpty()) return out;
        out.add(new double[]{path.get(0).latitude, path.get(0).longitude});
        double next = step, acc = 0;
        for (int i = 1; i < path.size(); i++) {
            KakaoRouteRepository.Point p = path.get(i - 1), q = path.get(i);
            double seg = SafetyRoutePlanner.meters(p.latitude, p.longitude, q.latitude, q.longitude);
            while (seg > 0 && next <= acc + seg && next <= maxLength) {
                double t = (next - acc) / seg;
                out.add(new double[]{p.latitude + (q.latitude - p.latitude) * t,
                        p.longitude + (q.longitude - p.longitude) * t});
                next += step;
            }
            acc += seg;
            if (next > maxLength) break;
        }
        return out;
    }

    static List<double[]> sampleFromEnd(List<KakaoRouteRepository.Point> path, double step, double maxLength) {
        List<KakaoRouteRepository.Point> reversed = new ArrayList<>(path);
        java.util.Collections.reverse(reversed);
        return sample(reversed, step, maxLength);
    }
}
