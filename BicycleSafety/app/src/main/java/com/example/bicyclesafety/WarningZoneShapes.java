package com.example.bicyclesafety;

import java.util.ArrayList;
import java.util.List;

/**
 * 사고다발 경고 원(150m)을 겹치는 것끼리 묶어 하나의 외곽선으로 그리기 위한 계산 (안드로이드 의존성 없음 → 단위 테스트 가능).
 *
 * 김지우(12/2): 겹치는 원을 하나의 매끈한 영역(볼록 껍질)으로 합쳐 겹침 얼룩을 없앰.
 * 윤현호(12/2) 보완: 겹침이 사슬처럼 이어지면(A-B, B-C, C-D…) 한 묶음이 1.5km 넘게 커지고
 *   볼록 껍질이 사고 지점이 없는 안쪽까지 진하게 칠해서 위험 범위가 실제보다 최대 1.7배 넓게 보였음 (잠실역 주변 실데이터).
 *   → 한 묶음의 지름을 {@link #MAX_GROUP_DIAMETER_METERS} 이하로 제한. 실데이터에서 칠해지는 면적이 실제 원 대비 약 1.1~1.2배.
 */
public final class WarningZoneShapes {
    private WarningZoneShapes() { }

    /** 두 원의 중심이 이보다 가까우면(= 150m 원이 겹치면) 같은 묶음 후보 */
    public static final double MERGE_DISTANCE_METERS = 300.0;
    /** 한 묶음 안 아무 두 지점 사이 거리의 최댓값 (이보다 넓어지면 새 묶음) */
    public static final double MAX_GROUP_DIAMETER_METERS = 450.0;
    /** 원 하나를 근사할 꼭짓점 수 */
    public static final int CIRCLE_SEGMENTS = 32;

    /**
     * 위도·경도 목록을 겹치는 것끼리 묶습니다. 입력 순서(가까운 지점부터)를 그대로 따라가며
     * 어떤 묶음의 한 지점과 300m 이내이면서 그 묶음 모든 지점과 450m 이내일 때만 그 묶음에 넣습니다.
     * @return 묶음별 원래 인덱스 목록
     */
    public static List<List<Integer>> group(double[] lat, double[] lng) {
        List<List<Integer>> groups = new ArrayList<>();
        int n = lat == null ? 0 : lat.length;
        for (int i = 0; i < n; i++) {
            List<Integer> target = null;
            for (List<Integer> g : groups) {
                boolean touches = false;
                boolean withinDiameter = true;
                for (int j : g) {
                    double dist = meters(lat[i], lng[i], lat[j], lng[j]);
                    if (dist < MERGE_DISTANCE_METERS) touches = true;
                    if (dist > MAX_GROUP_DIAMETER_METERS) { withinDiameter = false; break; }
                }
                if (touches && withinDiameter) { target = g; break; }
            }
            if (target == null) {
                target = new ArrayList<>();
                groups.add(target);
            }
            target.add(i);
        }
        return groups;
    }

    /**
     * 묶음 안 모든 지점에 반경 radius 원을 그렸을 때 그 원들을 감싸는 외곽선(볼록 껍질, 반시계 방향).
     * 지점이 1개면 원, 2개면 캡슐 모양.
     * @return {위도, 경도} 꼭짓점 목록
     */
    public static List<double[]> outline(double[] lat, double[] lng, List<Integer> group, double radius) {
        double lat0 = 0, lng0 = 0;
        for (int i : group) { lat0 += lat[i]; lng0 += lng[i]; }
        lat0 /= group.size();
        lng0 /= group.size();
        // 서울 범위의 짧은 거리라 위경도를 평면 미터 좌표로 바꿔 계산해도 오차가 거의 없음
        double metersPerLat = 111320.0;
        double metersPerLng = 111320.0 * Math.cos(Math.toRadians(lat0));
        List<double[]> samples = new ArrayList<>();
        for (int i : group) {
            double cx = (lng[i] - lng0) * metersPerLng;
            double cy = (lat[i] - lat0) * metersPerLat;
            for (int k = 0; k < CIRCLE_SEGMENTS; k++) {
                double angle = 2 * Math.PI * k / CIRCLE_SEGMENTS;
                samples.add(new double[]{cx + radius * Math.cos(angle), cy + radius * Math.sin(angle)});
            }
        }
        List<double[]> hull = convexHull(samples);
        List<double[]> result = new ArrayList<>();
        for (double[] h : hull) result.add(new double[]{lat0 + h[1] / metersPerLat, lng0 + h[0] / metersPerLng});
        return result;
    }

    /** Andrew's monotone chain 볼록 껍질 (반시계 방향, 시작점 중복 없음) */
    static List<double[]> convexHull(List<double[]> input) {
        List<double[]> pts = new ArrayList<>(input);
        pts.sort((a, b) -> a[0] != b[0] ? Double.compare(a[0], b[0]) : Double.compare(a[1], b[1]));
        int n = pts.size();
        List<double[]> result = new ArrayList<>();
        if (n < 3) { result.addAll(pts); return result; }
        double[][] hull = new double[2 * n][];
        int k = 0;
        for (int i = 0; i < n; i++) {
            while (k >= 2 && cross(hull[k - 2], hull[k - 1], pts.get(i)) <= 0) k--;
            hull[k++] = pts.get(i);
        }
        for (int i = n - 2, lower = k + 1; i >= 0; i--) {
            while (k >= lower && cross(hull[k - 2], hull[k - 1], pts.get(i)) <= 0) k--;
            hull[k++] = pts.get(i);
        }
        for (int i = 0; i < k - 1; i++) result.add(hull[i]);
        return result;
    }

    private static double cross(double[] o, double[] a, double[] b) {
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
    }

    static double meters(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.pow(Math.sin(dLat / 2), 2) + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLng / 2), 2);
        return 6371000.0 * 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
