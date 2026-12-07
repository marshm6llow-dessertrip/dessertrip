package com.example.dessertrip.ui.explore;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import com.example.dessertrip.R;
import com.example.dessertrip.data.GoogleCafeLinkRepository;
import com.example.dessertrip.data.GoogleCafeSearch;
import com.example.dessertrip.ui.cafe.CafeDetailSheet;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import android.widget.Toast;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;
import com.example.dessertrip.ui.explore.data.CafeDtos;

import android.graphics.drawable.Drawable;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.example.dessertrip.BuildConfig;
import com.example.dessertrip.ui.collect.data.CollectionDto;
import com.example.dessertrip.ui.trending.data.TrendingDessertDto;
import retrofit2.Call;

public class ExploreFragment extends Fragment {

    private static final int RED = Color.rgb(203, 75, 85);
    private static final int INK = Color.rgb(48, 43, 39);
    private static final int GRAY = Color.rgb(138, 125, 115);
    private static final int LINE = Color.rgb(231, 223, 213);
    private static final int PINK = Color.rgb(246, 231, 229);

    // 대한민국 범위 (제주·마라도·독도 포함)
    private static final LatLngBounds KOREA = new LatLngBounds(
            new LatLng(32.9, 124.5), new LatLng(38.7, 132.0));

    // 앱을 켤 때마다 바뀌는 값: 마커 스티커 랜덤 선택에 사용
    private static final long SESSION_SEED = new java.util.Random().nextLong();

    private java.util.List<TrendingDessertDto.Item> trendingItems =
            java.util.Collections.emptyList();

    private Call<TrendingDessertDto> trendingCall;
    private int trendingLoadVersion = 0;

    // {사용자가 치는 별칭, 실제로 찾을 정식 지명}
    private static final String[][] ALIASES = {
            {"홍대", "홍대입구역"},
            {"홍대입구", "홍대입구역"},
            {"성수", "성수동"},
            {"연남", "연남동"},
            {"강남", "강남역"},
            {"건대", "건대입구역"},
            {"이대", "이대역"},
            {"신촌", "신촌역"},
            {"잠실", "잠실역"},
            {"여의도", "여의도동"},
            {"해운대", "해운대구"},
            {"서면", "서면역"},
            {"경리단길", "이태원동"},
            {"익선동", "익선동"},
            {"북촌", "북촌한옥마을"},
            {"제주도", "제주특별자치도"}
    };

    // 필터 화면 항목
    private static final String[] DIST_LABELS = {"전체", "500m", "1km", "3km"};
    private static final int[] DIST_VALUES = {0, 500, 1000, 3000};
    private static final String[] DESSERTS = {
            "케이크", "소금빵", "까눌레", "쿠키", "휘낭시에", "크루아상", "기타"
    };

    private Marker selectedMarker;

    // 지도 확대 수준에 따른 마커 모양: 2 = 스티커와 이름, 0 = 작은 점
    private int markerStyle = 2;
    private Cafe selectedCafe;

    // 다른 화면(마이 > 저장한 카페)에서 "이 카페를 지도에서 보기"를 요청하면, 탐색 탭이 새로 만들어질 때 한 번 처리한다 (담당: 배시온)
    @Nullable private static PendingCafe pendingCafe;

    private static final class PendingCafe {
        @Nullable final String placeId;
        final String name;
        @Nullable final String address;
        final double latitude;
        final double longitude;

        PendingCafe(@Nullable String placeId, String name, @Nullable String address, double latitude, double longitude) {
            this.placeId = placeId;
            this.name = name;
            this.address = address;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    /** 탐색 탭으로 바꾸기 직전에 호출하면, 지도가 그 카페로 이동하고 카페 상세가 열린다. */
    public static void requestOpenCafe(@Nullable String googlePlaceId, @NonNull String name, @Nullable String address,
                                       double latitude, double longitude) {
        pendingCafe = new PendingCafe(googlePlaceId, name, address, latitude, longitude);
    }
    private CafeDetailSheet cafeSheet; // 카페 카드를 누르면 올라오는 카페 상세 시트 (ui/cafe, 담당: 배시온)
    private GoogleCafeLinkRepository cafeLinks; // 구글 카페 핀에 붙일 스티커 조회 (담당: 배시온)
    private int googleRequest; // 구글 주변 검색 요청 번호 (오래된 응답 무시)
    private Cafe[] cafes;
    private final java.util.Map<String, Bitmap> stickerBitmaps = new java.util.HashMap<>();
    private final java.util.Set<String> requestedUrls = new java.util.HashSet<>();
    private String searchKeyword = "";

    // 적용된 필터 (상단 칩과 필터 화면이 같은 값을 공유)
    private final java.util.Set<String> selectedDesserts = new java.util.LinkedHashSet<>();
    private int distanceLimit = 0;
    private boolean openOnly = false;

    // 필터 화면에서 고르는 중인 값 (적용 누르기 전)
    private final java.util.Set<String> draftDesserts = new java.util.LinkedHashSet<>();
    private int draftDistance = 0;
    private boolean draftOpen = false;

    private View filterView;
    private OnBackPressedCallback backCallback;

    // 상단 칩에서 지도를 다시 그릴 때 사용
    private GoogleMap currentMap;
    private Cafe[] currentCafes;

    private final java.util.List<Marker> markers = new java.util.ArrayList<>();
    private boolean suppressWatcher = false;
    private int suggestRequestId;
    private Runnable pendingSuggest;
    private final android.os.Handler uiHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());

    private interface ChipClick {
        void onClick(int index);
    }

    public ExploreFragment() {
        super(R.layout.fragment_explore);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
// 상태바 아래부터 탐색 콘텐츠가 시작되도록 처리
        View content = view.findViewById(R.id.explore_content);
        int baseTop = content.getPaddingTop();

        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.statusBars()
                            | WindowInsetsCompat.Type.displayCutout()
            );

            v.setPadding(
                    v.getPaddingLeft(),
                    baseTop + bars.top,
                    v.getPaddingRight(),
                    v.getPaddingBottom()
            );

            return insets;
        });

        ViewCompat.requestApplyInsets(content);
        // 카페 카드 → 카페 상세 시트 (담당: 배시온)
        cafeSheet = new CafeDetailSheet(this, view.findViewById(R.id.cafe_detail_sheet));
        cafeLinks = new GoogleCafeLinkRepository(requireContext());
        cafeSheet.setOnRecordCafe(this::startCafeRecord); // '이 카페 기록하기' → 장소가 채워진 기록 화면
        view.findViewById(R.id.explore_cafe_card).setOnClickListener(v -> {
            Cafe c = selectedCafe;
            if (c == null) return;
            if (c.placeId != null) {
                // 구글 카페: 장소 ID 로 바로 상세 (구글 정보 + 우리 기록)
                cafeSheet.show(c.placeId, c.name, c.position.latitude, c.position.longitude, null);
                cafeSheet.expand();
            } else {
                cafeSheet.showServerCafe(c.name, c.address, c.position.latitude, c.position.longitude);
            }
        });

        android.widget.EditText searchInput =
                view.findViewById(R.id.explore_search);

        // 예시 카페 (테스트용)
        // 스티커 이미지가 카페별로 생기면 STICKER 대신 각각의 R.drawable.xxx를 넣으세요
        final int STICKER = R.drawable.sample_yeonnam_cafe_a_dessert;

        cafes = new Cafe[]{
                new Cafe(new LatLng(37.5642, 126.9232),
                        "샘플 카페 A", "딸기 케이크 · 7,000원", "케이크", STICKER,
                        new Sticker("케이크", STICKER), new Sticker("쿠키", STICKER)),
                new Cafe(new LatLng(37.5627, 126.9250),
                        "샘플 카페 B", "버터 스콘 · 4,500원", "기타", 0),
                new Cafe(new LatLng(37.5660, 126.9262),
                        "샘플 카페 C", "소금빵 · 3,800원", "소금빵", 0,
                        new Sticker("소금빵", STICKER), new Sticker("크루아상", STICKER)),
                new Cafe(new LatLng(37.5590, 126.9300),
                        "샘플 카페 D", "바닐라 까눌레 · 4,200원", "까눌레", 0,
                        new Sticker("까눌레", STICKER)),
                new Cafe(new LatLng(37.5655, 126.9215),
                        "샘플 카페 E", "치즈 케이크 · 6,500원", "케이크", 0,
                        new Sticker("케이크", STICKER), new Sticker("까눌레", STICKER)),
                new Cafe(new LatLng(37.5700, 126.9400),
                        "샘플 카페 F", "초코칩 쿠키 · 3,500원", "쿠키", 0,
                        new Sticker("쿠키", STICKER)),
                new Cafe(new LatLng(37.5530, 126.9100),
                        "샘플 카페 G", "휘낭시에 세트 · 9,000원", "휘낭시에", 0,
                        new Sticker("휘낭시에", STICKER)),
                new Cafe(new LatLng(37.5450, 126.9400),
                        "샘플 카페 H", "버터 크루아상 · 4,800원", "크루아상", 0,
                        new Sticker("크루아상", STICKER), new Sticker("소금빵", STICKER))
        };

        currentCafes = cafes;
        syncTopChips(view);

        final GoogleMap[] mapRef = new GoogleMap[1];

        // 필터 버튼
        view.findViewById(R.id.explore_filter_button).setOnClickListener(v ->
                openFilter(view, mapRef, cafes));

        // 엔터/검색 버튼: 카페가 안 맞으면 동네 이름으로 보고 지도 이동
        Runnable runSearch = () -> {
            searchKeyword = searchInput.getText().toString().trim();
            hideSuggestions(view);

            GoogleMap map = mapRef[0];
            if (map == null) return;

            boolean hasCafeMatch = false;
            for (Cafe c : cafes) {
                if (matches(c, searchKeyword)) {
                    hasCafeMatch = true;
                    break;
                }
            }

            if (!searchKeyword.isEmpty() && !hasCafeMatch) {
                moveToArea(map, view, cafes, searchKeyword);
                return;
            }

            drawMarkers(map, view, cafes, null);
        };

        // 입력할 때마다 검색 + 연관 검색어 갱신
        searchInput.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable s) {
                if (suppressWatcher) return;
                searchKeyword = s.toString().trim();

                GoogleMap map = mapRef[0];
                if (map == null) return;

                drawMarkers(map, view, cafes, null);
                showSuggestions(view, searchInput, map, cafes, searchKeyword);
            }
        });

        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            boolean searchAction =
                    actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH;
            boolean enterKey = event != null
                    && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN;

            if (searchAction || enterKey) {
                runSearch.run();
                hideKeyboard(searchInput);
                return true;
            }
            return false;
        });

        SupportMapFragment mapFragment = (SupportMapFragment)
                getChildFragmentManager().findFragmentById(R.id.explore_map_container);

        if (mapFragment == null) return;

        mapFragment.getMapAsync(map -> {
            mapRef[0] = map;
            currentMap = map;
            if (getView() != view) return;

            LatLng center = new LatLng(37.5635, 126.9239);
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(center, 15f));
            map.getUiSettings().setZoomControlsEnabled(false);

            // 우리 앱 스타일 지도
            map.setMapStyle(com.google.android.gms.maps.model.MapStyleOptions
                    .loadRawResourceStyle(requireContext(), R.raw.map_style));

            // 대한민국 안에서만 이동·확대/축소
            map.setLatLngBoundsForCameraTarget(KOREA);
            map.setMinZoomPreference(6.5f);

            view.findViewById(R.id.map_zoom_in).setOnClickListener(v ->
                    map.animateCamera(CameraUpdateFactory.zoomIn()));

            view.findViewById(R.id.map_zoom_out).setOnClickListener(v ->
                    map.animateCamera(CameraUpdateFactory.zoomOut()));

            // 내 위치로 다시 이동
            view.findViewById(R.id.map_my_location).setOnClickListener(v ->
                    startAtMyLocation(map, view, cafes));

            // 이 지역 검색: 지금 보이는 범위에서 구글 주변 카페를 다시 찾는다
            view.findViewById(R.id.search_this_area).setOnClickListener(v -> {
                loadGoogleCafes(view, map, map.getCameraPosition().target);
                updateAreaName(view, map.getCameraPosition().target);
            });

            map.setOnMapClickListener(latLng -> hideSuggestions(view));

            map.setOnMarkerClickListener(marker -> {
                if (!(marker.getTag() instanceof Cafe)) return false;
                hideSuggestions(view);
                selectMarker(view, marker);
                return true;
            });

            map.setOnCameraIdleListener(() -> {
                int style = styleFor(map.getCameraPosition().zoom);
                if (style != markerStyle) {
                    markerStyle = style;
                    for (Marker m : markers) {
                        applyIcon(m, (Cafe) m.getTag(), m == selectedMarker);
                    }
                }
                updateVisibleCount(map, view);
            });

            drawMarkers(map, view, cafes, null);
            // 마이 > 저장한 카페에서 들어왔으면 그 카페로, 아니면 내 위치로 (담당: 배시온)
            PendingCafe open = pendingCafe;
            pendingCafe = null;
            if (open != null) {
                LatLng pos = new LatLng(open.latitude, open.longitude);
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(pos, 17f));
                updateAreaName(view, pos);
                if (open.placeId != null && !open.placeId.isEmpty()) {
                    cafeSheet.show(open.placeId, open.name, open.latitude, open.longitude, null);
                    cafeSheet.expand();
                } else {
                    cafeSheet.showServerCafe(open.name, open.address, open.latitude, open.longitude);
                }
            } else {
                startAtMyLocation(map, view, cafes);
            }
            // 카페 상세 시트의 "지도 보기" → 해당 카페로 카메라 이동
            cafeSheet.setOnShowOnMap(c -> map.animateCamera(CameraUpdateFactory.newLatLngZoom(
                    new LatLng(c.getLatitude(), c.getLongitude()), 17f)));
            // 지도 핀 = 구글 주변 카페 (실패하면 우리 서버 카페로 대신)
            loadGoogleCafes(view, map, map.getCameraPosition().target);
        });
    }

    // 현재 위치

    private Runnable onLocationGranted;

    private final androidx.activity.result.ActivityResultLauncher<String[]> locationPermission =
            registerForActivityResult(
                    new androidx.activity.result.contract.ActivityResultContracts
                            .RequestMultiplePermissions(),
                    result -> {
                        boolean granted =
                                Boolean.TRUE.equals(result.get(
                                        android.Manifest.permission.ACCESS_FINE_LOCATION))
                                        || Boolean.TRUE.equals(result.get(
                                        android.Manifest.permission.ACCESS_COARSE_LOCATION));
                        Runnable task = onLocationGranted;
                        onLocationGranted = null;
                        if (granted && task != null && isAdded()) task.run();
                    });

    // 카페 상세의 '이 카페 기록하기' (담당: 배시온)
    private boolean startingRecord;
    @Nullable private String lastRecordPlaceId;
    // 기록을 저장하고 돌아오면 지도 핀 스티커를 다시 불러와 방금 붙인 스티커가 보이게 한다.
    private final androidx.activity.result.ActivityResultLauncher<android.content.Intent> cafeRecordLauncher =
            registerForActivityResult(
                    new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() != android.app.Activity.RESULT_OK) return;
                        // 카페 상세가 새 기록을 보도록 캐시를 비운다
                        if (lastRecordPlaceId != null) {
                            com.example.dessertrip.data.CafeDessertRepository.invalidate(lastRecordPlaceId);
                        }
                        View screen = getView();
                        if (!isAdded() || screen == null || currentMap == null) return;
                        loadGoogleCafes(screen, currentMap, currentMap.getCameraPosition().target);
                    });


    private void startCafeRecord(@NonNull com.example.dessertrip.data.model.Cafe cafe) {
        if (startingRecord) return;
        String name = cafe.getName();
        String address = cafe.getAddress();
        String googleId = cafe.getPlaceId();
        boolean isGoogle = googleId != null && !googleId.startsWith("dummy-");

        // 이미 우리 DB에 있는 카페 (스티커가 붙은 핀, 서버 카페)
        Cafe pin = selectedCafe;
        if (pin != null && pin.cafeId > 0 && TextUtils.equals(pin.name, name)) {
            launchCafeRecord(pin.cafeId, name, address, isGoogle ? googleId : pin.placeId);
            return;
        }
        if (!isGoogle) {
            // 예시 카페 등 서버에 연결할 수 없는 카페: 장소는 기록 화면에서 고르게 한다
            Toast.makeText(requireContext(), "장소는 기록 화면에서 골라 주세요.", Toast.LENGTH_SHORT).show();
            cafeRecordLauncher.launch(new android.content.Intent(requireContext(),
                    com.example.dessertrip.ui.record.RecordActivity.class));
            return;
        }
        // 구글 카페: 서버에 연결(없으면 생성)해 우리 cafe_id 를 받은 뒤 기록 화면으로
        startingRecord = true;
        cafeLinks.ensure(googleId, name, address, cafe.getLatitude(), cafe.getLongitude(),
                new GoogleCafeLinkRepository.Result<GoogleCafeLinkRepository.LinkedCafe>() {
                    @Override public void onSuccess(@NonNull GoogleCafeLinkRepository.LinkedCafe data) {
                        startingRecord = false;
                        if (!isAdded()) return;
                        launchCafeRecord(data.cafeId, name, address, googleId);
                    }

                    @Override public void onFailed(@NonNull String message) {
                        startingRecord = false;
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void launchCafeRecord(int cafeId, String name, @Nullable String address, @Nullable String googleId) {
        lastRecordPlaceId = googleId;
        cafeRecordLauncher.launch(com.example.dessertrip.ui.record.RecordActivity.forCafe(
                requireContext(), cafeId, name, address, googleId));
    }

    private boolean hasLocationPermission() {
        return androidx.core.content.ContextCompat.checkSelfPermission(requireContext(),
                android.Manifest.permission.ACCESS_FINE_LOCATION)
                == android.content.pm.PackageManager.PERMISSION_GRANTED
                || androidx.core.content.ContextCompat.checkSelfPermission(requireContext(),
                android.Manifest.permission.ACCESS_COARSE_LOCATION)
                == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    // 권한이 있으면 바로 내 위치로, 없으면 권한을 물어본 뒤 이동
    private void startAtMyLocation(GoogleMap map, View screen, Cafe[] cafes) {
        if (hasLocationPermission()) {
            moveToMyLocation(map, screen, cafes);
            return;
        }

        onLocationGranted = () -> {
            if (getView() == screen) moveToMyLocation(map, screen, cafes);
        };
        locationPermission.launch(new String[]{
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
        });
    }

    @SuppressWarnings({"deprecation", "MissingPermission"})
    private void moveToMyLocation(GoogleMap map, View screen, Cafe[] cafes) {
        map.setMyLocationEnabled(true);
        map.getUiSettings().setMyLocationButtonEnabled(false);

        android.location.LocationManager lm = (android.location.LocationManager)
                requireContext().getSystemService(android.content.Context.LOCATION_SERVICE);
        if (lm == null) return;

        android.location.Location best = null;
        for (String provider : lm.getProviders(true)) {
            android.location.Location l = lm.getLastKnownLocation(provider);
            if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
        }
        if (best != null) {
            goToLocation(map, screen, cafes, best);
            return;
        }

        String provider = null;
        if (lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)) {
            provider = android.location.LocationManager.NETWORK_PROVIDER;
        } else if (lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)) {
            provider = android.location.LocationManager.GPS_PROVIDER;
        }
        if (provider == null) return;

        lm.requestSingleUpdate(provider, new android.location.LocationListener() {
            public void onLocationChanged(@NonNull android.location.Location location) {
                goToLocation(map, screen, cafes, location);
            }

            public void onStatusChanged(String p, int status, Bundle extras) {}

            public void onProviderEnabled(@NonNull String p) {}

            public void onProviderDisabled(@NonNull String p) {}
        }, android.os.Looper.getMainLooper());
    }

    private void goToLocation(GoogleMap map, View screen, Cafe[] cafes,
                              android.location.Location loc) {
        if (getView() != screen) return;

        LatLng pos = new LatLng(loc.getLatitude(), loc.getLongitude());
        if (!KOREA.contains(pos)) return;

        map.animateCamera(CameraUpdateFactory.newLatLngZoom(pos, 15f),
                new GoogleMap.CancelableCallback() {
                    @Override
                    public void onFinish() {
                        if (getView() != screen) return;
                        drawMarkers(map, screen, ExploreFragment.this.cafes, null);
                        updateAreaName(screen, pos);
                        loadGoogleCafes(screen, map, pos); // 내 위치 주변 카페
                    }

                    @Override
                    public void onCancel() {}
                });
    }

    // 상단 디저트 칩 (중복 선택, 필터와 같은 값 공유)

    private void syncTopChips(View screen) {
        LinearLayout box = screen.findViewById(R.id.category_box);
        if (box == null) return;

        box.removeAllViews();
        addTopChip(box, screen, "전체", selectedDesserts.isEmpty());
        for (String dessert : DESSERTS) {
            addTopChip(box, screen, dessert, selectedDesserts.contains(dessert));
        }
    }

    private void addTopChip(LinearLayout box, View screen, String label, boolean sel) {
        TextView chip = new TextView(requireContext());
        chip.setText(label);
        chip.setGravity(Gravity.CENTER);
        chip.setTextSize(14f);
        chip.setPadding(dp(14), 0, dp(14), 0);
        chip.setTextColor(sel ? Color.WHITE : INK);
        chip.setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
        chip.setBackground(rounded(sel ? RED : Color.WHITE, 18,
                sel ? RED : LINE, 1));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        if (box.getChildCount() > 0) params.leftMargin = dp(8);
        box.addView(chip, params);

        chip.setOnClickListener(v -> {
            if (label.equals("전체")) {
                selectedDesserts.clear();
            } else {
                toggle(selectedDesserts, label);
            }

            syncTopChips(screen);

            if (currentMap != null && currentCafes != null) {
                drawMarkers(currentMap, screen, currentCafes, null);
            }
        });
    }

    // 필터 화면

    private void openFilter(View screen, GoogleMap[] mapRef, Cafe[] cafes) {
        if (filterView != null) return;

        hideKeyboard(screen);
        hideSuggestions(screen);

        ViewGroup content = requireActivity().findViewById(android.R.id.content);
        filterView = LayoutInflater.from(requireContext())
                .inflate(R.layout.layout_explore_filter, content, false);
        content.addView(filterView);

        // 상태바와 내비게이션 바 영역만큼 여백을 줘서 제목과 버튼이 가려지지 않게 함
        final int padLeft = filterView.getPaddingLeft();
        final int padTop = filterView.getPaddingTop();
        final int padRight = filterView.getPaddingRight();
        final int padBottom = filterView.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(filterView, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(padLeft + bars.left, padTop + bars.top,
                    padRight + bars.right, padBottom + bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(filterView);

        // 지금 적용된 값에서 시작
        draftDesserts.clear();
        draftDesserts.addAll(selectedDesserts);
        draftDistance = distanceLimit;
        draftOpen = openOnly;

        // 시스템 뒤로가기 = 필터 닫기
        backCallback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                closeFilter();
            }
        };
        requireActivity().getOnBackPressedDispatcher()
                .addCallback(getViewLifecycleOwner(), backCallback);

        TextView reset = filterView.findViewById(R.id.filter_reset);
        TextView apply = filterView.findViewById(R.id.filter_apply);
        reset.setBackground(rounded(Color.WHITE, 28, LINE, 1));
        apply.setBackground(rounded(RED, 28, Color.TRANSPARENT, 0));

        filterView.findViewById(R.id.filter_back).setOnClickListener(v -> closeFilter());

        reset.setOnClickListener(v -> {
            draftDesserts.clear();
            draftDistance = 0;
            draftOpen = false;
            renderFilter();
        });

        apply.setOnClickListener(v -> {
            selectedDesserts.clear();
            selectedDesserts.addAll(draftDesserts);
            distanceLimit = draftDistance;
            openOnly = draftOpen;

            syncTopChips(screen);
            closeFilter();

            GoogleMap map = mapRef[0];
            if (map != null) drawMarkers(map, screen, cafes, null);
        });

        renderFilter();
    }

    private void closeFilter() {
        if (backCallback != null) {
            backCallback.remove();
            backCallback = null;
        }
        if (filterView != null) {
            ViewGroup parent = (ViewGroup) filterView.getParent();
            if (parent != null) parent.removeView(filterView);
            filterView = null;
        }
    }

    // 필터 화면의 칩·토글·요약을 draft 값 기준으로 다시 그림
    private void renderFilter() {
        if (filterView == null) return;

        // 거리 (하나만 선택)
        boolean[] distOn = new boolean[DIST_LABELS.length];
        for (int i = 0; i < DIST_LABELS.length; i++) {
            distOn[i] = DIST_VALUES[i] == draftDistance;
        }
        renderChips(filterView.findViewById(R.id.filter_distance_box),
                DIST_LABELS, distOn, i -> {
                    draftDistance = DIST_VALUES[i];
                    renderFilter();
                });

        // 디저트 (여러 개 선택)
        boolean[] dessertOn = new boolean[DESSERTS.length];
        for (int i = 0; i < DESSERTS.length; i++) {
            dessertOn[i] = draftDesserts.contains(DESSERTS[i]);
        }
        renderChips(filterView.findViewById(R.id.filter_dessert_box),
                DESSERTS, dessertOn, i -> {
                    toggle(draftDesserts, DESSERTS[i]);
                    renderFilter();
                });

        // 영업 중 토글 (UI만)
        SwitchCompat sw = filterView.findViewById(R.id.filter_open_switch);
        sw.setOnCheckedChangeListener(null);
        sw.setChecked(draftOpen);
        sw.setOnCheckedChangeListener((b, checked) -> {
            draftOpen = checked;
            renderFilter();
        });

        // 선택한 조건 요약
        java.util.List<String> items = new java.util.ArrayList<>();
        if (draftDistance > 0) {
            for (int i = 0; i < DIST_VALUES.length; i++) {
                if (DIST_VALUES[i] == draftDistance) items.add(DIST_LABELS[i] + " 이내");
            }
        }
        items.addAll(draftDesserts);
        if (draftOpen) items.add("영업 중");

        filterView.findViewById(R.id.filter_summary_box)
                .setBackground(rounded(PINK, 16, Color.TRANSPARENT, 0));
        TextView title = filterView.findViewById(R.id.filter_summary_title);
        TextView text = filterView.findViewById(R.id.filter_summary_text);

        if (items.isEmpty()) {
            title.setText("선택한 조건이 없어요");
            text.setText("조건을 고르면 여기에 모아 보여드려요.");
        } else {
            title.setText("선택한 조건 " + items.size() + "개");
            text.setText(TextUtils.join(" · ", items));
        }
    }

    private void toggle(java.util.Set<String> set, String value) {
        if (!set.remove(value)) set.add(value);
    }

    // 칩을 화면 너비에 맞춰 자동으로 줄바꿈하며 그림
    private void renderChips(LinearLayout box, String[] labels, boolean[] on, ChipClick click) {
        box.removeAllViews();

        float available = getResources().getDisplayMetrics().widthPixels - dp(48);
        float used = 0;
        LinearLayout row = null;

        for (int i = 0; i < labels.length; i++) {
            boolean sel = on[i];

            TextView chip = new TextView(requireContext());
            chip.setText(labels[i]);
            chip.setGravity(Gravity.CENTER);
            chip.setTextSize(14f);
            chip.setPadding(dp(16), 0, dp(16), 0);
            chip.setTextColor(sel ? RED : GRAY);
            chip.setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
            chip.setBackground(rounded(sel ? PINK : Color.WHITE, 20,
                    sel ? RED : LINE, 1));

            float width = chip.getPaint().measureText(labels[i]) + dp(32) + dp(6);

            if (row == null || used + dp(8) + width > available) {
                row = new LinearLayout(requireContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                if (box.getChildCount() > 0) rowParams.topMargin = dp(10);
                box.addView(row, rowParams);
                used = 0;
            }

            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
            if (used > 0) chipParams.leftMargin = dp(8);
            used += (used > 0 ? dp(8) : 0) + width;
            row.addView(chip, chipParams);

            final int index = i;
            chip.setOnClickListener(v -> click.onClick(index));
        }
    }

    // 연관 검색어

    private String resolveAlias(String input) {
        for (String[] alias : ALIASES) {
            if (alias[0].startsWith(input) || input.startsWith(alias[0])) {
                return alias[1];
            }
        }
        return input;
    }

    @SuppressWarnings("deprecation")
    private void showSuggestions(View screen, android.widget.EditText searchInput,
                                 GoogleMap map, Cafe[] cafes, String input) {
        LinearLayout box = screen.findViewById(R.id.explore_suggestions);
        box.removeAllViews();

        if (pendingSuggest != null) uiHandler.removeCallbacks(pendingSuggest);
        final int requestId = ++suggestRequestId;

        if (input.isEmpty()) {
            box.setVisibility(View.GONE);
            return;
        }

        // 1) 카페는 바로 표시
        int count = 0;
        for (Cafe cafe : cafes) {
            if (count >= 3) break;
            if (!matches(cafe, input)) continue;

            String tail = cafe.category.isEmpty() ? "" : "  ·  " + cafe.category;
            addSuggestionRow(box, "☕  " + cafe.name + tail, v ->
                    pickCafe(screen, searchInput, map, cafes, cafe));
            count++;
        }
        box.setVisibility(count == 0 ? View.GONE : View.VISIBLE);

        // 2) 지명은 입력이 0.3초 멈추면 Geocoder로 검색해서 추가
        pendingSuggest = () -> new Thread(() -> {
            java.util.List<android.location.Address> results = null;
            try {
                android.location.Geocoder geocoder = new android.location.Geocoder(
                        requireContext().getApplicationContext(), java.util.Locale.KOREAN);
                results = geocoder.getFromLocationName(
                        resolveAlias(input), 5, 32.9, 124.5, 38.7, 132.0);
            } catch (java.io.IOException | IllegalArgumentException
                     | IllegalStateException ignored) {
            }

            final java.util.List<android.location.Address> list =
                    results == null ? new java.util.ArrayList<>() : results;

            uiHandler.post(() -> {
                if (getView() != screen || requestId != suggestRequestId) return;

                java.util.Set<String> seen = new java.util.HashSet<>();
                for (android.location.Address a : list) {
                    String line = a.getAddressLine(0);
                    if (line == null) continue;

                    String addr = line.replace("대한민국 ", "").trim();

                    // 한글이 전혀 없는 결과(영문 주소)는 건너뜀
                    if (!addr.matches(".*[가-힣].*")) continue;

                    // 섞인 영문 단어 제거
                    addr = addr.replaceAll("[A-Za-z][A-Za-z\\-.]*", "")
                            .replaceAll("\\s+", " ").trim();

                    // 도로명·번지는 잘라내고 시/구/동 단위까지만
                    StringBuilder region = new StringBuilder();
                    for (String token : addr.split("\\s+")) {
                        if (token.matches(".*(로|길)\\d*(번길)?$")
                                || token.matches("\\d+(-\\d+)?")) break;
                        if (region.length() > 0) region.append(' ');
                        region.append(token);
                    }

                    String area = region.length() == 0 ? addr : region.toString();
                    final String label = area.contains(input) ? area : input + " · " + area;
                    if (label.isEmpty() || !seen.add(label)) continue;

                    final LatLng pos = new LatLng(a.getLatitude(), a.getLongitude());
                    addSuggestionRow(box, "📍  " + label, v ->
                            pickPlace(screen, searchInput, map, cafes, input, pos));
                }

                if (box.getChildCount() == 0) {
                    addSuggestionRow(box, "검색 결과가 없어요", null);
                }
                box.setVisibility(View.VISIBLE);
            });
        }).start();

        uiHandler.postDelayed(pendingSuggest, 300);
    }

    private void addSuggestionRow(LinearLayout box, String text, View.OnClickListener click) {
        TextView row = new TextView(requireContext());
        row.setText(text);
        row.setTextColor(INK);
        row.setTextSize(14f);
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        row.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        if (click != null) {
            row.setOnClickListener(click);
        } else {
            row.setTextColor(GRAY);
        }
        box.addView(row);
    }

    private void hideSuggestions(View screen) {
        LinearLayout box = screen.findViewById(R.id.explore_suggestions);
        if (box != null) box.setVisibility(View.GONE);
    }

    private void pickCafe(View screen, android.widget.EditText searchInput,
                          GoogleMap map, Cafe[] cafes, Cafe cafe) {
        setSearchText(searchInput, cafe.name);
        searchKeyword = cafe.name;
        hideSuggestions(screen);
        hideKeyboard(searchInput);

        map.animateCamera(CameraUpdateFactory.newLatLngZoom(cafe.position, 16f));
        drawMarkers(map, screen, cafes, null);
        updateAreaName(screen, cafe.position);

        for (Marker m : markers) {
            if (m.getTag() == cafe) {
                selectMarker(screen, m);
                break;
            }
        }
    }

    private void pickPlace(View screen, android.widget.EditText searchInput,
                           GoogleMap map, Cafe[] cafes, String typed, LatLng pos) {
        setSearchText(searchInput, typed);
        searchKeyword = "";
        hideSuggestions(screen);
        hideKeyboard(searchInput);

        map.animateCamera(CameraUpdateFactory.newLatLngZoom(pos, 15f),
                new GoogleMap.CancelableCallback() {
                    @Override
                    public void onFinish() {
                        if (getView() != screen) return;
                        drawMarkers(map, screen, cafes, null);
                        updateAreaName(screen, pos);
                        loadGoogleCafes(screen, map, pos);
                    }

                    @Override
                    public void onCancel() {}
                });
    }

    private void setSearchText(android.widget.EditText searchInput, String text) {
        suppressWatcher = true;
        searchInput.setText(text);
        searchInput.setSelection(text.length());
        suppressWatcher = false;
    }

    private void hideKeyboard(View anyView) {
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager)
                        requireContext().getSystemService(
                                android.content.Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(anyView.getWindowToken(), 0);
    }

    private boolean matches(Cafe cafe, String keyword) {
        if (keyword == null || keyword.isEmpty()) return true;
        String k = keyword.toLowerCase(java.util.Locale.KOREAN);
        return cafe.name.toLowerCase(java.util.Locale.KOREAN).contains(k)
                || cafe.menu.toLowerCase(java.util.Locale.KOREAN).contains(k)
                || cafe.category.toLowerCase(java.util.Locale.KOREAN).contains(k);
    }

    // 선택한 디저트가 이 카페의 대표 디저트이거나 저장된 스티커에 있으면 표시
    private boolean matchesDessert(Cafe cafe) {
        if (selectedDesserts.isEmpty()) return true;
        if (selectedDesserts.contains(cafe.category)) return true;
        for (Sticker s : cafe.stickers) {
            if (selectedDesserts.contains(s.category)) return true;
        }
        return false;
    }

    // 이 카페에 저장된 스티커 중 하나를 랜덤으로 고름
    // - 앱을 켤 때마다 다른 스티커 (SESSION_SEED)
    // - 같은 실행 중에는 같은 필터 상태에서 항상 같은 스티커 (깜빡임 방지)
    // - 디저트를 선택했으면 그 디저트 스티커만 후보
    @Nullable
    private Sticker pickSticker(Cafe cafe) {
        java.util.List<Sticker> pool = new java.util.ArrayList<>();
        for (Sticker s : cafe.stickers) {
            if (selectedDesserts.isEmpty() || selectedDesserts.contains(s.category)) {
                pool.add(s);
            }
        }
        if (pool.isEmpty()) return null;

        long seed = SESSION_SEED
                ^ (cafe.name.hashCode() * 31L)
                ^ selectedDesserts.hashCode();
        return pool.get(new java.util.Random(seed).nextInt(pool.size()));
    }

    @Nullable
    private Bitmap stickerBitmap(@Nullable Sticker sticker) {
        if (sticker == null) return null;

        if (sticker.res != 0) {
            android.graphics.BitmapFactory.Options options =
                    new android.graphics.BitmapFactory.Options();
            options.inScaled = false;
            return android.graphics.BitmapFactory.decodeResource(
                    getResources(), sticker.res, options);
        }
        return sticker.url == null ? null : stickerBitmaps.get(sticker.url);
    }

    private String fullUrl(String url) {
        if (url.startsWith("http")) return url;
        return BuildConfig.BASE_URL + (url.startsWith("/") ? url.substring(1) : url);
    }

    // 동네 이동

    @SuppressWarnings("deprecation")
    private void moveToArea(GoogleMap map, View screen, Cafe[] cafes, String query) {
        android.location.Geocoder geocoder = new android.location.Geocoder(
                requireContext().getApplicationContext(), java.util.Locale.KOREAN);

        new Thread(() -> {
            LatLng target = null;
            try {
                java.util.List<android.location.Address> results =
                        geocoder.getFromLocationName(
                                resolveAlias(query), 1, 32.9, 124.5, 38.7, 132.0);
                if (results != null && !results.isEmpty()) {
                    target = new LatLng(results.get(0).getLatitude(),
                            results.get(0).getLongitude());
                }
            } catch (java.io.IOException | IllegalArgumentException ignored) {}

            final LatLng finalTarget = target;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                if (getView() != screen || finalTarget == null) return;

                searchKeyword = "";

                map.animateCamera(CameraUpdateFactory.newLatLngZoom(finalTarget, 15f),
                        new GoogleMap.CancelableCallback() {
                            @Override
                            public void onFinish() {
                                if (getView() != screen) return;
                                drawMarkers(map, screen, cafes, null);
                                updateAreaName(screen, finalTarget);
                                loadGoogleCafes(screen, map, finalTarget); // 검색한 동네 주변 카페
                            }

                            @Override
                            public void onCancel() {}
                        });
            });
        }).start();
    }

    private int areaRequestId;

    @SuppressWarnings("deprecation")
    private void updateAreaName(View screen, LatLng center) {
        TextView areaName = screen.findViewById(R.id.explore_area_name);
        int requestId = ++areaRequestId;

        android.location.Geocoder geocoder = new android.location.Geocoder(
                requireContext().getApplicationContext(), java.util.Locale.KOREAN);

        new Thread(() -> {
            String name = null;

            try {
                java.util.List<android.location.Address> results =
                        geocoder.getFromLocation(center.latitude, center.longitude, 1);

                if (results != null && !results.isEmpty()) {
                    android.location.Address address = results.get(0);
                    String line = address.getAddressLine(0);

                    if (line != null) {
                        java.util.regex.Matcher matcher = java.util.regex.Pattern
                                .compile("(?:^|\\s)([가-힣]+[동읍면])(?=\\s|$)")
                                .matcher(line);
                        if (matcher.find()) name = matcher.group(1);
                    }

                    if (name == null) name = address.getSubLocality();
                    if (name == null) name = address.getLocality();
                    if (name == null) name = address.getAdminArea();
                }
            } catch (java.io.IOException | IllegalArgumentException ignored) {
            }

            String text = name == null ? "지역 정보 없음" : name;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                if (getView() == screen && requestId == areaRequestId) {
                    areaName.setText(text);
                }
            });
        }).start();
    }

    // 마커
    private void drawMarkers(GoogleMap map, View screen, Cafe[] cafes,
                             @Nullable LatLngBounds bounds) {

        map.clear();
        markers.clear();
        selectedMarker = null;
        selectedCafe = null;
        markerStyle = styleFor(map.getCameraPosition().zoom);

        LatLng mapCenter = map.getCameraPosition().target;
        float[] distance = new float[1];

        for (Cafe cafe : cafes) {
            if (bounds != null && !bounds.contains(cafe.position)) continue;

            // 디저트 종류 (비어 있으면 전체)
            if (!matchesDessert(cafe)) continue;

            // 거리: 지도 중심 기준
            if (distanceLimit > 0) {
                Location.distanceBetween(
                        mapCenter.latitude, mapCenter.longitude,
                        cafe.position.latitude, cafe.position.longitude, distance);
                if (distance[0] > distanceLimit) continue;
            }

            if (!matches(cafe, searchKeyword)) continue;

            Marker marker = map.addMarker(new MarkerOptions().position(cafe.position));
            if (marker == null) continue;

            marker.setTag(cafe);
            markers.add(marker);
            applyIcon(marker, cafe, false);
        }

        updateVisibleCount(map, screen);
        showCafe(screen, null);
    }
    private void selectMarker(View screen, Marker next) {
        Cafe cafe = (Cafe) next.getTag();

        if (selectedCafe == cafe) {
            next.setZIndex(0f);
            applyIcon(next, cafe, false);

            selectedMarker = null;
            selectedCafe = null;

            showCafe(screen, null);
            return;
        }

        if (selectedMarker != null) {
            Cafe oldCafe = (Cafe) selectedMarker.getTag();
            selectedMarker.setZIndex(0f);
            applyIcon(selectedMarker, oldCafe, false);
        }

        next.setZIndex(1f);
        applyIcon(next, cafe, true);

        selectedMarker = next;
        selectedCafe = cafe;

        showCafe(screen, cafe);
    }
    // ===== 구글 주변 카페 핀 + 스티커 (담당: 배시온) =====
    // 지도 핀은 구글 주변 카페. 누군가 그 카페에서 기록해 스티커가 있으면 장소 ID 로 찾아 말풍선 위에 띄운다.

    @Override
    public void onResume() {
        super.onResume();

        View screen = getView();

        if (screen != null) {
            loadTrendingDesserts(screen);
        }
    }

    private void loadGoogleCafes(View screen, GoogleMap map, LatLng center) {
        final int request = ++googleRequest;
        final LatLngBounds bounds =
                map.getProjection().getVisibleRegion().latLngBounds;

        GoogleCafeSearch.searchNearby(
                requireContext(), center, visibleRadius(map),
                new GoogleCafeSearch.Callback() {
                    @Override
                    public void onResult(
                            @NonNull java.util.List<GoogleCafeSearch.NearbyCafe> found) {

                        if (!isAdded() || getView() != screen
                                || request != googleRequest) return;

                        Cafe[] loaded = new Cafe[found.size()];

                        for (int i = 0; i < loaded.length; i++) {
                            GoogleCafeSearch.NearbyCafe g = found.get(i);

                            loaded[i] = new Cafe(
                                    g.position, g.name, g.typeLabel, "", 0);

                            loaded[i].placeId = g.placeId;
                        }

                        mergeServerCafes(screen, map, loaded, bounds, request);
                    }

                    @Override
                    public void onFailed(@NonNull String reason) {
                        if (!isAdded() || getView() != screen
                                || request != googleRequest) return;

                        mergeServerCafes(
                                screen, map, new Cafe[0], bounds, request);
                    }
                });
    }

    private void mergeServerCafes(
            View screen, GoogleMap map,
            Cafe[] googleCafes, LatLngBounds bounds, int request) {

        String boundsParam = bounds.southwest.latitude + ","
                + bounds.southwest.longitude + ","
                + bounds.northeast.latitude + ","
                + bounds.northeast.longitude;

        DessertApplication.container(requireContext())
                .cafeRepository.getCafes(null, boundsParam,
                        new ApiCallback<CafeDtos.CafeListResponse>() {

                            @Override
                            public void onSuccess(CafeDtos.CafeListResponse data) {
                                if (!isAdded() || getView() != screen
                                        || request != googleRequest) return;

                                java.util.Map<String, Cafe> merged =
                                        new java.util.LinkedHashMap<>();

                                // 1. 구글 검색 결과 추가
                                for (Cafe cafe : googleCafes) {
                                    if (cafe.placeId != null) {
                                        merged.put(cafe.placeId, cafe);
                                    }
                                }

                                // 2. 자체 DB 카페 추가
                                if (data != null && data.cafes != null) {
                                    for (CafeDtos.CafeItem c : data.cafes) {

                                        LatLng position =
                                                new LatLng(c.latitude, c.longitude);

                                        if (!bounds.contains(position)) continue;

                                        String placeId = c.googlePlaceId;

                                        if (placeId == null || placeId.isEmpty()) {
                                            placeId = null;
                                        }

                                        String key = placeId != null
                                                ? placeId : "server:" + c.cafeId;

                                        // 중복 카페는 서버 정보만 보완
                                        if (merged.containsKey(key)) {
                                            Cafe existing = merged.get(key);
                                            existing.cafeId = c.cafeId;
                                            existing.address = c.address;
                                            continue;
                                        }

                                        Cafe cafe = new Cafe(
                                                position,
                                                c.cafeName == null ? "" : c.cafeName,
                                                c.address == null ? "" : c.address,
                                                "", 0);

                                        cafe.placeId = placeId;
                                        cafe.cafeId = c.cafeId;
                                        cafe.address = c.address;

                                        merged.put(key, cafe);
                                    }
                                }

                                // 3. 합쳐진 카페 목록 표시
                                Cafe[] loaded =
                                        merged.values().toArray(new Cafe[0]);

                                cafes = loaded;
                                currentCafes = loaded;

                                drawMarkers(map, screen, loaded, null);
                                loadPinStickers(screen, map, loaded, request);
                            }

                            @Override
                            public void onError(ApiError error) {
                                if (!isAdded() || getView() != screen
                                        || request != googleRequest) return;

                                cafes = googleCafes;
                                currentCafes = googleCafes;

                                drawMarkers(map, screen, googleCafes, null);
                                loadPinStickers(screen, map, googleCafes, request);
                            }
                        });
    }

    /** 핀들의 장소 ID 로 서버에 등록된 스티커를 받아 핀에 붙인다 */
    private void loadPinStickers(View screen, GoogleMap map, Cafe[] pins, int request) {
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (Cafe c : pins) if (c.placeId != null) ids.add(c.placeId);
        cafeLinks.stickers(ids, new GoogleCafeLinkRepository.Result<java.util.List<GoogleCafeLinkRepository.CafeStickers>>() {
            @Override
            public void onSuccess(@NonNull java.util.List<GoogleCafeLinkRepository.CafeStickers> result) {
                if (!isAdded() || getView() != screen || request != googleRequest || result.isEmpty()) return;
                java.util.Map<String, GoogleCafeLinkRepository.CafeStickers> byPlace = new java.util.HashMap<>();
                for (GoogleCafeLinkRepository.CafeStickers cs : result) byPlace.put(cs.googlePlaceId, cs);

                Cafe[] merged = new Cafe[pins.length];
                for (int i = 0; i < pins.length; i++) {
                    Cafe pin = pins[i];
                    GoogleCafeLinkRepository.CafeStickers cs = pin.placeId == null ? null : byPlace.get(pin.placeId);
                    if (cs == null || cs.stickers == null || cs.stickers.isEmpty()) {
                        merged[i] = pin;
                        continue;
                    }
                    java.util.List<Sticker> stickers = new java.util.ArrayList<>();
                    for (GoogleCafeLinkRepository.StickerItem it : cs.stickers) {
                        if (it.stickerImgUrl == null || it.stickerImgUrl.isEmpty()) continue;
                        stickers.add(new Sticker(it.categoryName == null ? "" : it.categoryName, fullUrl(it.stickerImgUrl)));
                    }
                    GoogleCafeLinkRepository.StickerItem first = cs.stickers.get(0);
                    String menu = first.dessertName == null || first.dessertName.isEmpty() ? pin.menu
                            : (cs.stickerCount > 1 ? first.dessertName + " 외 " + (cs.stickerCount - 1) + "개" : first.dessertName);
                    Cafe withStickers = new Cafe(pin.position, pin.name, menu,
                            first.categoryName == null ? "" : first.categoryName, 0, stickers.toArray(new Sticker[0]));
                    withStickers.placeId = pin.placeId;
                    withStickers.address = pin.address;
                    withStickers.cafeId = cs.cafeId;
                    merged[i] = withStickers;
                }
                cafes = merged;
                currentCafes = merged;
                drawMarkers(map, screen, cafes, null);
                preloadStickers(screen, merged);
            }

            @Override
            public void onFailed(@NonNull String message) {
                // 스티커를 못 받아도 카페 핀은 그대로 둔다
            }
        });
    }

    /** 지금 화면에 보이는 범위의 반지름 (m) — 구글 주변 검색 범위 */
    private static double visibleRadius(GoogleMap map) {
        LatLngBounds b = map.getProjection().getVisibleRegion().latLngBounds;
        LatLng c = map.getCameraPosition().target;
        float[] d = new float[1];
        Location.distanceBetween(c.latitude, c.longitude, b.northeast.latitude, b.northeast.longitude, d);
        return d[0];
    }

    private void loadCafes(View screen, GoogleMap map) {
        DessertApplication.container(requireContext()).cafeRepository.getCafes(null, null,
                new ApiCallback<CafeDtos.CafeListResponse>() {
                    @Override
                    public void onSuccess(CafeDtos.CafeListResponse data) {
                        if (!isAdded() || getView() != screen
                                || data == null || data.cafes == null) return;
                        loadMyDesserts(screen, map, data.cafes);
                    }

                    @Override
                    public void onError(ApiError error) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(),
                                "카페를 불러오지 못해 예시 카페를 보여드려요", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void loadMyDesserts(View screen, GoogleMap map,
                                java.util.List<CafeDtos.CafeItem> serverCafes) {
        DessertApplication.container(requireContext()).cafeRepository.getMyCollection(
                new ApiCallback<CollectionDto>() {
                    @Override
                    public void onSuccess(CollectionDto data) {
                        applyServerCafes(screen, map, serverCafes,
                                data == null ? null : data.stickers);
                    }

                    @Override
                    public void onError(ApiError error) {
                        applyServerCafes(screen, map, serverCafes, null);
                    }
                });
    }

    private void applyServerCafes(View screen, GoogleMap map,
                                  java.util.List<CafeDtos.CafeItem> serverCafes,
                                  @Nullable java.util.List<CollectionDto.Item> mine) {
        if (!isAdded() || getView() != screen) return;

        java.util.Map<Long, java.util.List<CollectionDto.Item>> byCafe = new java.util.HashMap<>();
        if (mine != null) {
            for (CollectionDto.Item item : mine) {
                if (item.cafeId == null) continue;
                byCafe.computeIfAbsent(item.cafeId, k -> new java.util.ArrayList<>()).add(item);
            }
        }

        Cafe[] loaded = new Cafe[serverCafes.size()];
        for (int i = 0; i < loaded.length; i++) {
            CafeDtos.CafeItem c = serverCafes.get(i);
            String menu = c.address == null ? "" : c.address;
            String category = "";
            java.util.List<Sticker> stickers = new java.util.ArrayList<>();

            java.util.List<CollectionDto.Item> saved = byCafe.get((long) c.cafeId);
            if (saved != null && !saved.isEmpty()) {
                CollectionDto.Item first = saved.get(0);
                if (first.dessertName != null && !first.dessertName.isEmpty()) {
                    menu = first.dessertName;
                }
                if (first.dessertCategoryName != null) category = first.dessertCategoryName;

                for (CollectionDto.Item item : saved) {
                    if (item.stickerImgUrl == null || item.stickerImgUrl.isEmpty()) continue;
                    stickers.add(new Sticker(
                            item.dessertCategoryName == null ? "" : item.dessertCategoryName,
                            fullUrl(item.stickerImgUrl)));
                }
            }

            loaded[i] = new Cafe(new LatLng(c.latitude, c.longitude), c.cafeName,
                    menu, category, 0, stickers.toArray(new Sticker[0]));
            loaded[i].address = c.address; // 카페 상세 시트에서 주소 표시
            loaded[i].placeId = c.googlePlaceId == null || c.googlePlaceId.isEmpty() ? null : c.googlePlaceId;
            loaded[i].cafeId = c.cafeId;
        }

        cafes = loaded;
        currentCafes = loaded;
        drawMarkers(map, screen, cafes, null);
        preloadStickers(screen, loaded);
    }

    private void preloadStickers(View screen, Cafe[] list) {
        for (Cafe cafe : list) {
            for (Sticker s : cafe.stickers) {
                if (s.url == null || !requestedUrls.add(s.url)) continue;

                final String url = s.url;
                Glide.with(requireContext().getApplicationContext())
                        .asBitmap()
                        .load(url)
                        .into(new CustomTarget<Bitmap>(300, 300) {
                            @Override
                            public void onResourceReady(@NonNull Bitmap resource,
                                                        @Nullable Transition<? super Bitmap> transition) {
                                stickerBitmaps.put(url, resource);
                                if (getView() != screen) return;

                                for (Marker m : markers) {
                                    applyIcon(m, (Cafe) m.getTag(), m == selectedMarker);
                                }
                                if (selectedCafe != null) showCafe(screen, selectedCafe);
                            }

                            @Override
                            public void onLoadFailed(@Nullable Drawable errorDrawable) {
                                requestedUrls.remove(url);
                            }

                            @Override
                            public void onLoadCleared(@Nullable Drawable placeholder) {}
                        });
            }
        }
    }

    private void loadTrendingDesserts(View screen) {
        final int version = ++trendingLoadVersion;

        if (trendingCall != null) {
            trendingCall.cancel();
        }

        trendingItems = java.util.Collections.emptyList();

        if (selectedCafe != null) {
            showCafe(screen, selectedCafe);
        }

        trendingCall = DessertApplication.container(requireContext())
                .trendingDessertRepository.getTrendingDesserts(
                        new ApiCallback<TrendingDessertDto>() {

                            @Override
                            public void onSuccess(TrendingDessertDto data) {
                                if (!isAdded()
                                        || getView() != screen
                                        || version != trendingLoadVersion) return;

                                trendingItems =
                                        data != null && data.items != null
                                                ? data.items
                                                : java.util.Collections.emptyList();

                                if (selectedCafe != null) {
                                    showCafe(screen, selectedCafe);
                                }
                            }

                            @Override
                            public void onError(ApiError error) {
                                if (!isAdded()
                                        || getView() != screen
                                        || version != trendingLoadVersion) return;

                                trendingItems = java.util.Collections.emptyList();

                                if (selectedCafe != null) {
                                    showCafe(screen, selectedCafe);
                                }
                            }
                        });
    }

    private void showCafe(View screen, @Nullable Cafe cafe) {
        View card = screen.findViewById(R.id.explore_cafe_card);

        if (cafe == null && cafeSheet != null && cafeSheet.isShowing()) cafeSheet.hide();

        if (cafe == null) {
            card.setVisibility(View.GONE);
            return;
        }

        card.setVisibility(View.VISIBLE);
        TextView name = screen.findViewById(R.id.cafe_name);
        TextView menu = screen.findViewById(R.id.cafe_menu);
        ImageView photo = screen.findViewById(R.id.cafe_photo);
        View photoFrame = screen.findViewById(R.id.cafe_photo_frame);
        TextView trend = screen.findViewById(R.id.cafe_trend);

        name.setText(cafe.name);
        menu.setText(cafe.menu);

        // 스티커가 있으면 스티커, 없으면 카페 사진, 둘 다 없으면 빈 칸
        Bitmap stickerBmp = stickerBitmap(pickSticker(cafe));
        if (stickerBmp != null) {
            photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            photo.setImageBitmap(stickerBmp);
        } else if (cafe.cardPhoto != 0) {
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            photo.setImageResource(cafe.cardPhoto);
        } else {
            photo.setImageDrawable(null);
        }
        photoFrame.setVisibility(View.VISIBLE);

        // 인기 디저트 카테고리에 해당하는 카페만 배너 표시
        TrendingDessertDto.Item trending = findTrendingItem(cafe);

        if (trending == null) {
            trend.setVisibility(View.GONE);
        } else {
            trend.setText(
                    "지금 뜨는 디저트 TOP "
                            + trending.rank
                            + " · "
                            + trending.categoryName
            );

            trend.setBackground(
                    rounded(PINK, 12, Color.TRANSPARENT, 0)
            );

            trend.setVisibility(View.VISIBLE);
        }
    }

    @Nullable
    private TrendingDessertDto.Item findTrendingItem(Cafe cafe) {

        TrendingDessertDto.Item best = null;

        for (TrendingDessertDto.Item item : trendingItems) {

            if (item == null || item.categoryName == null) continue;

            boolean matched = item.categoryName.equals(cafe.category);

            if (!matched) {
                for (Sticker sticker : cafe.stickers) {
                    if (item.categoryName.equals(sticker.category)) {
                        matched = true;
                        break;
                    }
                }
            }

            if (matched && (best == null || item.rank < best.rank)) {
                best = item;
            }
        }

        return best;
    }
    private int styleFor(float zoom) {
        return zoom >= 14f ? 2 : 0;
    }

    private void applyIcon(Marker marker, Cafe cafe, boolean selected) {
        boolean dot = markerStyle == 0 && !selected;
        marker.setIcon(dot ? createDotIcon() : createMarkerIcon(cafe, selected));
        marker.setAnchor(0.5f, dot ? 0.5f : 1f);
    }

    private BitmapDescriptor createDotIcon() {
        int size = dp(14);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        android.graphics.Paint paint =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        paint.setColor(Color.WHITE);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        paint.setColor(RED);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - dp(2), paint);

        return BitmapDescriptorFactory.fromBitmap(bitmap);
    }

    private void updateVisibleCount(GoogleMap map, View screen) {
        LatLngBounds visible = map.getProjection().getVisibleRegion().latLngBounds;
        int count = 0;
        for (Marker m : markers) {
            if (visible.contains(m.getPosition())) count++;
        }

        TextView resultText = screen.findViewById(R.id.explore_result_count);
        resultText.setText("검색 결과 " + count + "개");
    }

    private BitmapDescriptor createMarkerIcon(Cafe cafe, boolean selected) {
        View pin = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_explore_marker, null);

        View frame = pin.findViewById(R.id.marker_photo_frame);
        TextView label = pin.findViewById(R.id.marker_label);

        // 저장된 스티커 중 랜덤으로 고른 하나
        Bitmap sticker = stickerBitmap(pickSticker(cafe));

        frame.setVisibility(sticker != null ? View.INVISIBLE : View.GONE);
        int bubbleColor = selected ? RED : Color.WHITE;
        label.setText(cafe.name);
        label.setTextColor(selected ? Color.WHITE : INK);
        label.setBackground(rounded(bubbleColor, 8, Color.TRANSPARENT, 0));

        pin.measure(
                View.MeasureSpec.makeMeasureSpec(dp(112), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        pin.layout(0, 0, pin.getMeasuredWidth(), pin.getMeasuredHeight());

        Bitmap bitmap = Bitmap.createBitmap(
                pin.getMeasuredWidth(),
                pin.getMeasuredHeight() + dp(6),
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        android.graphics.Paint paint = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG
                        | android.graphics.Paint.FILTER_BITMAP_FLAG);

        pin.draw(canvas);

        if (sticker != null) {
            int inset = dp(5);
            float scale = Math.min(
                    (frame.getWidth() - 2f * inset) / sticker.getWidth(),
                    (frame.getHeight() - 2f * inset) / sticker.getHeight());
            float width = sticker.getWidth() * scale;
            float height = sticker.getHeight() * scale;
            float left = frame.getLeft() + (frame.getWidth() - width) / 2f;
            float top = frame.getTop() + (frame.getHeight() - height) / 2f;
            android.graphics.RectF dest =
                    new android.graphics.RectF(left, top, left + width, top + height);

            if (selected) {
                paint.setColorFilter(new android.graphics.PorterDuffColorFilter(
                        RED, android.graphics.PorterDuff.Mode.SRC_IN));
                for (int i = 0; i < 16; i++) {
                    double angle = i * Math.PI / 8;
                    canvas.save();
                    canvas.translate(
                            (float) Math.cos(angle) * dp(2),
                            (float) Math.sin(angle) * dp(2));
                    canvas.drawBitmap(sticker, null, dest, paint);
                    canvas.restore();
                }
                paint.setColorFilter(null);
            }

            canvas.drawBitmap(sticker, null, dest, paint);
        }

        float x = bitmap.getWidth() / 2f;
        float y = label.getBottom();
        android.graphics.Path tail = new android.graphics.Path();
        tail.moveTo(x - dp(6), y - dp(2));
        tail.lineTo(x + dp(6), y - dp(2));
        tail.lineTo(x, bitmap.getHeight());
        tail.close();

        paint.setColor(bubbleColor);
        canvas.drawPath(tail, paint);

        return BitmapDescriptorFactory.fromBitmap(bitmap);
    }

    private GradientDrawable rounded(int color, int radius, int strokeColor, int strokeWidth) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));

        if (strokeWidth > 0) {
            shape.setStroke(dp(strokeWidth), strokeColor);
        }

        return shape;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroyView() {

        // 인기 디저트 API 요청 정리
        trendingLoadVersion++;

        if (trendingCall != null) {
            trendingCall.cancel();
            trendingCall = null;
        }

        trendingItems = java.util.Collections.emptyList();

        // 기존 지도 관련 정리
        closeFilter();
        currentMap = null;
        currentCafes = null;
        selectedMarker = null;
        selectedCafe = null;
        markers.clear();

        super.onDestroyView();
    }
    // 사용자가 테이스팅 노트로 저장한 스티커 (디저트 종류 + 이미지)
    private static class Sticker {
        final String category;
        final int res;
        final String url;

        Sticker(String category, int res) {
            this.category = category;
            this.res = res;
            this.url = null;
        }

        Sticker(String category, String url) {
            this.category = category;
            this.res = 0;
            this.url = url;
        }
    }

    private static class Cafe {
        final LatLng position;
        final String name;
        final String menu;
        final String category;
        final int cardPhoto;
        final java.util.List<Sticker> stickers;
        @Nullable String address; // 서버 카페 주소 (카페 상세 시트용, 예시 카페는 null)
        @Nullable String placeId; // 구글 장소 ID (구글 카페 핀, 담당: 배시온)
        int cafeId;               // 우리 DB 카페 번호 (스티커가 등록된 카페만, 없으면 0)

        Cafe(LatLng position, String name, String menu,
             String category, int cardPhoto, Sticker... stickers) {
            this.position = position;
            this.name = name;
            this.menu = menu;
            this.category = category;
            this.cardPhoto = cardPhoto;
            this.stickers = java.util.Arrays.asList(stickers);
        }
    }
}