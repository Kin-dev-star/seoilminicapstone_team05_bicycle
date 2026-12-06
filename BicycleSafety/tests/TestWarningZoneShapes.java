package com.example.bicyclesafety;

import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** 경고 원 묶음·외곽선 테스트 (실제 사고 데이터 2,079건 사용) */
public class TestWarningZoneShapes {
    static int pass, fail;
    static void check(String n, boolean ok) { if (ok) pass++; else { fail++; System.out.println("FAIL " + n); } }

    static boolean inside(List<double[]> poly, double lat, double lng) {
        // 반시계 볼록 다각형: 모든 변의 왼쪽(외적 >= 0)
        for (int i = 0; i < poly.size(); i++) {
            double[] a = poly.get(i), b = poly.get((i + 1) % poly.size());
            double cr = (b[1] - a[1]) * (lat - a[0]) - (b[0] - a[0]) * (lng - a[1]);
            if (cr < -1e-12) return false;
        }
        return true;
    }

    public static void main(String[] args) throws Exception {
        String json = new String(Files.readAllBytes(Paths.get("app/src/main/assets/seoul_bicycle_accidents.json")), "UTF-8");
        Matcher m = Pattern.compile("\"latitude\":\\s*([0-9.]+),\\s*\"longitude\":\\s*([0-9.]+)").matcher(json);
        List<double[]> all = new ArrayList<>();
        while (m.find()) all.add(new double[]{Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2))});
        check("real data loaded", all.size() == 2079);

        double[][] centers = {{37.5133, 127.1000}, {37.5885, 127.0870}, {37.6551, 127.0613}, {37.5156, 126.9073}};
        for (double[] c : centers) {
            List<double[]> near = new ArrayList<>();
            for (double[] p : all) if (WarningZoneShapes.meters(c[0], c[1], p[0], p[1]) < 3500) near.add(p);
            near.sort(Comparator.comparingDouble(p -> WarningZoneShapes.meters(c[0], c[1], p[0], p[1])));
            near = near.subList(0, Math.min(40, near.size()));
            double[] lat = new double[near.size()], lng = new double[near.size()];
            for (int i = 0; i < lat.length; i++) { lat[i] = near.get(i)[0]; lng[i] = near.get(i)[1]; }
            List<List<Integer>> groups = WarningZoneShapes.group(lat, lng);
            int total = 0;
            double maxDia = 0;
            boolean allCovered = true;
            for (List<Integer> g : groups) {
                total += g.size();
                for (int a : g) for (int b : g)
                    maxDia = Math.max(maxDia, WarningZoneShapes.meters(lat[a], lng[a], lat[b], lng[b]));
                List<double[]> hull = WarningZoneShapes.outline(lat, lng, g, 150);
                for (int i : g) if (!inside(hull, lat[i], lng[i])) allCovered = false;
            }
            String tag = String.format("@%.4f,%.4f", c[0], c[1]);
            check("every point in exactly one group " + tag, total == lat.length);
            check("group diameter <= 450m " + tag + " (" + Math.round(maxDia) + ")", maxDia <= WarningZoneShapes.MAX_GROUP_DIAMETER_METERS + 1e-6);
            check("hazard points inside their outline " + tag, allCovered);
            check("dense area split into several groups " + tag, groups.size() >= 4);
        }

        // 한 점: 반지름 150m 원 (32각형)
        double[] la = {37.5}, ln = {127.0};
        List<double[]> circle = WarningZoneShapes.outline(la, ln, List.of(0), 150);
        check("single point → 32 vertices", circle.size() == 32);
        boolean radiusOk = true;
        for (double[] v : circle) if (Math.abs(WarningZoneShapes.meters(37.5, 127.0, v[0], v[1]) - 150) > 2) radiusOk = false;
        check("single point radius 150m", radiusOk);

        // 두 점 200m 간격 → 한 묶음, 500m 간격 → 두 묶음
        double dLat = 200 / 111320.0;
        check("200m apart merges", WarningZoneShapes.group(new double[]{37.5, 37.5 + dLat}, new double[]{127, 127}).size() == 1);
        check("500m apart separate", WarningZoneShapes.group(new double[]{37.5, 37.5 + 2.5 * dLat}, new double[]{127, 127}).size() == 2);
        // 250m 간격 사슬 5개(전체 1km) → 한 덩어리가 되지 않음
        double[] chainLat = new double[5], chainLng = new double[5];
        for (int i = 0; i < 5; i++) { chainLat[i] = 37.5 + i * 250 / 111320.0; chainLng[i] = 127; }
        check("1km chain is split", WarningZoneShapes.group(chainLat, chainLng).size() >= 2);
        check("empty safe", WarningZoneShapes.group(new double[0], new double[0]).isEmpty());

        System.out.println("WarningZoneShapes: " + pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
