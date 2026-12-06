package com.example.bicyclesafety;

/**
 * 길 안내 중 지도에 보이는 "내 위치 화살표" 색상 목록 (설정 > 주행 > 안내 화살표 색상).
 *
 * 색마다 줌 단계별 PNG 이미지(res/drawable-nodpi/ic_nav_arrow_색_zNN.png)를 미리 만들어 두고,
 * 기존과 똑같이 리소스 ID로 카카오맵 라벨 스타일을 만듭니다. (실행 중에 그림을 새로 그리지 않음)
 * 파란색(기본)은 원래 화살표 이미지(ic_nav_self_arrow_*)를 그대로 씁니다.
 * 빨간색은 사고 다발 구간 표시와 헷갈리지 않도록 일부러 넣지 않았습니다.
 */
public final class NavArrowColors {
    private NavArrowColors() { }

    public static final String DEFAULT_KEY = "blue";

    /** 설정 화면에 보여 줄 한 가지 색 */
    public static final class Option {
        public final String key;
        public final String label;
        /** 설정 화면 미리보기용 큰 화살표 이미지 */
        public final int previewIcon;
        /** 줌 단계별 이미지: MainActivity.MARKER_ZOOM_LEVELS 와 같은 순서·개수(8개) */
        public final int[] zoomIcons;

        Option(String key, String label, int... zoomIcons) {
            this.key = key;
            this.label = label;
            this.zoomIcons = zoomIcons;
            this.previewIcon = zoomIcons[zoomIcons.length - 1];
        }
    }

    public static final Option[] OPTIONS = {
            new Option("blue", "파랑",
                    R.drawable.ic_nav_self_arrow_z10, R.drawable.ic_nav_self_arrow_z12,
                    R.drawable.ic_nav_self_arrow_z13, R.drawable.ic_nav_self_arrow_z14,
                    R.drawable.ic_nav_self_arrow_z15, R.drawable.ic_nav_self_arrow_z16,
                    R.drawable.ic_nav_self_arrow_z17, R.drawable.ic_nav_self_arrow),
            new Option("green", "초록",
                    R.drawable.ic_nav_arrow_green_z10, R.drawable.ic_nav_arrow_green_z12,
                    R.drawable.ic_nav_arrow_green_z13, R.drawable.ic_nav_arrow_green_z14,
                    R.drawable.ic_nav_arrow_green_z15, R.drawable.ic_nav_arrow_green_z16,
                    R.drawable.ic_nav_arrow_green_z17, R.drawable.ic_nav_arrow_green),
            new Option("orange", "주황",
                    R.drawable.ic_nav_arrow_orange_z10, R.drawable.ic_nav_arrow_orange_z12,
                    R.drawable.ic_nav_arrow_orange_z13, R.drawable.ic_nav_arrow_orange_z14,
                    R.drawable.ic_nav_arrow_orange_z15, R.drawable.ic_nav_arrow_orange_z16,
                    R.drawable.ic_nav_arrow_orange_z17, R.drawable.ic_nav_arrow_orange),
            new Option("purple", "보라",
                    R.drawable.ic_nav_arrow_purple_z10, R.drawable.ic_nav_arrow_purple_z12,
                    R.drawable.ic_nav_arrow_purple_z13, R.drawable.ic_nav_arrow_purple_z14,
                    R.drawable.ic_nav_arrow_purple_z15, R.drawable.ic_nav_arrow_purple_z16,
                    R.drawable.ic_nav_arrow_purple_z17, R.drawable.ic_nav_arrow_purple),
            new Option("pink", "분홍",
                    R.drawable.ic_nav_arrow_pink_z10, R.drawable.ic_nav_arrow_pink_z12,
                    R.drawable.ic_nav_arrow_pink_z13, R.drawable.ic_nav_arrow_pink_z14,
                    R.drawable.ic_nav_arrow_pink_z15, R.drawable.ic_nav_arrow_pink_z16,
                    R.drawable.ic_nav_arrow_pink_z17, R.drawable.ic_nav_arrow_pink),
            new Option("navy", "남색",
                    R.drawable.ic_nav_arrow_navy_z10, R.drawable.ic_nav_arrow_navy_z12,
                    R.drawable.ic_nav_arrow_navy_z13, R.drawable.ic_nav_arrow_navy_z14,
                    R.drawable.ic_nav_arrow_navy_z15, R.drawable.ic_nav_arrow_navy_z16,
                    R.drawable.ic_nav_arrow_navy_z17, R.drawable.ic_nav_arrow_navy),
    };

    /** 저장된 키에 맞는 색. 모르는 값(예전 버전 등)이면 기본 파랑 */
    public static Option find(String key) {
        if (key != null) {
            for (Option option : OPTIONS) {
                if (option.key.equals(key)) return option;
            }
        }
        return OPTIONS[0];
    }
}
