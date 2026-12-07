package com.example.dessertrip.ui.cafe;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.example.dessertrip.R;
import com.example.dessertrip.data.CafeDessertRepository;
import com.example.dessertrip.data.CafeDessertsDto;
import com.example.dessertrip.data.DummyCafeData;
import com.example.dessertrip.data.GoogleCafeLinkRepository;
import com.example.dessertrip.data.GoogleCafeSearch;
import com.example.dessertrip.data.GooglePlaceLoader;
import com.example.dessertrip.data.model.Cafe;
import com.example.dessertrip.data.model.CafeRecord;
import com.example.dessertrip.data.model.MenuItem;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetBehavior;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 지도에서 핀을 눌렀을 때 올라오는 카페 상세 바텀시트 (담당: 배시온)
 * 메뉴 탭 디자인은 Figma "디저트립 · 카페 상세"를 따른다.
 *
 * 사용법 (지도 화면 onViewCreated 안에서):
 *   CafeDetailSheet sheet = new CafeDetailSheet(this, view.findViewById(R.id.cafe_detail_sheet));
 *   sheet.show(placeId);   // 핀 클릭 시
 *   sheet.hide();          // 지도 빈 곳 클릭 시
 *
 * 상태: 숨김 → (핀 클릭) 요약 → (끌어올리기/요약 탭) 전체 상세
 * 뒤로가기: 전체 상세 → 요약 → 숨김 순서로 닫힌다.
 *
 * 데이터:
 * - 예시(dummy-) 카페: DummyCafeData
 * - 구글 카페: 이름·주소·영업시간·평점·전화·웹사이트·사진은 구글,
 *   메뉴(기록된 디저트)·기록(공유 게시글)·별점은 우리 서버 (GET /api/v1/cafes/google/{placeId}/desserts)
 */
public class CafeDetailSheet {

    /** 시트에서 지도 화면에 알려줄 동작 */
    public interface CafeAction {
        void run(@NonNull Cafe cafe);
    }

    private static final int PEEK_HEIGHT_DP = 164; // 카드 높이를 재기 전 기본값 (실제 높이로 다시 맞춤)
    private static final int TOOLBAR_HEIGHT_DP = 57;
    private static final int MENU_PREVIEW_COUNT = 2; // Figma: 대표 메뉴 2개
    private static final int MENU_COLUMNS = 2;
    private static final int MENU_GAP_DP = 12;
    private static final int MENU_ROW_GAP_DP = 16;

    private final Context context;
    private final View sheet;
    private final BottomSheetBehavior<View> behavior;
    private final OnBackPressedCallback backCallback;

    private final View peek;
    private final View toolbar;
    private final NestedScrollView scroll;
    private final RecyclerView photoList;
    private final TextView photoCounter;
    private final LinearLayout menuGrid;
    private final TextView allMenuButton;
    private final LinearLayout recordsList;
    private final View tabRow;
    private final TextView[] tabs;
    private final View[] tabPages;
    private final ImageButton bookmarkButton;

    private final CafePhotoAdapter photoAdapter = new CafePhotoAdapter();
    // 서버에서 받은 "이 카페에서 기록된 디저트" (있으면 더미 메뉴 대신 표시)
    @Nullable private List<MenuItem> recordedMenus;
    // 접힌 카드에 보여줄 "가장 많이 기록된 디저트" 줄 (없으면 null)
    @Nullable private String topRecordedLine;
    // 디저트립 기록 별점 통계 (서버). 별점 기록이 0개면 구글 별점을 보여준다
    @Nullable private Double recordRatingAvg;
    private int recordRatingCount;
    // 지금 보이는 구글 사진의 올린 사람 (출처 표시용, 우리 사진이면 비어 있음)
    private final java.util.List<String> photoAuthors = new java.util.ArrayList<>();
    private final PagerSnapHelper photoSnapHelper = new PagerSnapHelper();

    // 저장(북마크)한 카페의 장소 ID. 서버 응답(카페 상세의 bookmarked)과 저장/해제 결과로 맞춘다.
    // 예시(dummy-) 카페는 서버에 없으므로 앱 실행 중에만 기억한다.
    private static final Set<String> bookmarkedIds = new HashSet<>();
    private boolean bookmarkBusy;
    private long saveCount;
    private int serverRecordCount = -1;   // 서버 기록 수 (아직 모르면 -1)

    @Nullable private Cafe cafe;
    @Nullable private GooglePlaceLoader.GooglePlace googlePlace; // 지금 카페의 구글 정보 (없으면 null)
    @Nullable private CafeAction onShowOnMap;
    @Nullable private CafeAction onRecordCafe;
    @Nullable private Runnable onHidden;
    private boolean menuExpanded;
    private int topOverlap = -1;
    private Typeface tabTypeface; // 앱 기본 글꼴(굵기 없는 상태)

    private int serverRequest; // showServerCafe 의 구글 찾기 요청 번호 (오래된 응답 무시용)

    public CafeDetailSheet(@NonNull androidx.activity.ComponentActivity activity, @NonNull View sheetView) {
        this(activity, activity, sheetView);
    }

    public CafeDetailSheet(@NonNull Fragment host, @NonNull View sheetView) {
        this(host.requireActivity(), host.getViewLifecycleOwner(), sheetView);
    }

    private CafeDetailSheet(@NonNull androidx.activity.ComponentActivity activity,
                            @NonNull androidx.lifecycle.LifecycleOwner lifecycleOwner,
                            @NonNull View sheetView) {
        this.context = activity;
        this.sheet = sheetView;

        ViewGroup.LayoutParams params = sheet.getLayoutParams();
        if (params instanceof CoordinatorLayout.LayoutParams
                && ((CoordinatorLayout.LayoutParams) params).getBehavior() == null) {
            ((CoordinatorLayout.LayoutParams) params).setBehavior(new BottomSheetBehavior<>());
        }

        behavior = BottomSheetBehavior.from(sheet);
        behavior.setHideable(true);
        behavior.setSkipCollapsed(false);
        behavior.setFitToContents(true);
        behavior.setPeekHeight(dp(PEEK_HEIGHT_DP));
        behavior.setState(BottomSheetBehavior.STATE_HIDDEN);

        peek = sheet.findViewById(R.id.sheet_peek);
        toolbar = sheet.findViewById(R.id.sheet_toolbar);
        scroll = sheet.findViewById(R.id.sheet_scroll);
        photoList = sheet.findViewById(R.id.rv_cafe_photos);
        photoCounter = sheet.findViewById(R.id.tv_photo_counter);
        menuGrid = sheet.findViewById(R.id.menu_grid);
        allMenuButton = sheet.findViewById(R.id.btn_all_menu);
        recordsList = sheet.findViewById(R.id.records_list);
        tabs = new TextView[]{
                sheet.findViewById(R.id.tab_menu),
                sheet.findViewById(R.id.tab_info),
                sheet.findViewById(R.id.tab_records)};
        tabRow = (View) tabs[0].getParent();
        tabPages = new View[]{
                sheet.findViewById(R.id.tab_page_menu),
                sheet.findViewById(R.id.tab_page_info),
                sheet.findViewById(R.id.tab_page_records)};
        bookmarkButton = sheet.findViewById(R.id.btn_cafe_bookmark);

        setUpPhotoList();
        setUpTabs();
        setUpClicks();

        backCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                if (behavior.getState() == BottomSheetBehavior.STATE_EXPANDED) {
                    behavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
                } else {
                    hide();
                }
            }
        };
        activity.getOnBackPressedDispatcher()
                .addCallback(lifecycleOwner, backCallback);

        behavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
            @Override
            public void onStateChanged(@NonNull View bottomSheet, int newState) {
                backCallback.setEnabled(newState != BottomSheetBehavior.STATE_HIDDEN);
                if (newState == BottomSheetBehavior.STATE_COLLAPSED) {
                    applyProgress(0f);
                    scroll.scrollTo(0, 0);
                } else if (newState == BottomSheetBehavior.STATE_EXPANDED) {
                    applyProgress(1f);
                } else if (newState == BottomSheetBehavior.STATE_HIDDEN) {
                    applyProgress(0f);
                    scroll.scrollTo(0, 0);
                    if (onHidden != null) onHidden.run();
                }
            }

            @Override
            public void onSlide(@NonNull View bottomSheet, float slideOffset) {
                applyProgress(Math.max(0f, slideOffset));
            }
        });
    }

    // ----- 지도 화면에서 부르는 메서드 -----

    /** 핀을 눌렀을 때: 해당 카페 요약을 아래에 띄운다. */
    public void show(@Nullable String placeId) {
        show(placeId, null, 0, 0, null);
    }

    /**
     * 구글 주변 검색으로 찍은 핀처럼 우리 데이터가 없는 카페도 띄울 수 있게
     * 핀의 이름·좌표·종류를 같이 받는다. 상세 정보는 구글에서 채운다.
     */
    public void show(@Nullable String placeId, @Nullable String name,
                     double latitude, double longitude, @Nullable String category) {
        // 예시 카페는 더미, 구글 카페는 구글 정보 + 우리 서버 기록(loadRecordedDesserts)
        Cafe found = DummyCafeData.findById(placeId);
        if (found == null && GooglePlaceLoader.isGooglePlaceId(placeId)) {
            found = Cafe.fromGoogle(placeId, name == null ? "" : name, latitude, longitude, category);
        }
        if (found == null) {
            Toast.makeText(context, "카페 정보를 찾을 수 없어요.", Toast.LENGTH_SHORT).show();
            return;
        }
        open(found);
    }

    /**
     * 우리 서버 카페(탐색 지도 카드)를 띄운다. 이름·주소로 바로 보여주고,
     * 구글에서 같은 가게를 찾으면 구글 정보(사진·영업시간·전화 등)로 다시 채운다.
     */
    public void showServerCafe(@NonNull String name, @Nullable String address, double latitude, double longitude) {
        final int request = ++serverRequest;
        open(Cafe.fromServer(name, address, latitude, longitude));
        expand(); // 카드가 이미 요약이라 바로 전체 상세로
        com.example.dessertrip.data.GoogleCafeSearch.findPlaceId(context, name,
                new com.google.android.gms.maps.model.LatLng(latitude, longitude), placeId -> {
                    // 그사이 시트를 닫았거나 다른 카페를 눌렀으면 무시
                    if (request != serverRequest || placeId == null || !isShowing()) return;
                    show(placeId, name, latitude, longitude, null);
                });
    }

    private void open(Cafe found) {
        bind(found);
        loadGooglePlace(found.getPlaceId());
        loadRecordedDesserts(found.getPlaceId());
        scroll.scrollTo(0, 0);
        if (behavior.getState() != BottomSheetBehavior.STATE_EXPANDED) {
            applyProgress(0f);
            behavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
        }
    }

    /** 시트를 전체 상세로 펼친다 (탐색 화면의 카드가 이미 요약일 때) */
    public void expand() {
        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    /** 지도 빈 곳을 눌렀을 때 등: 시트를 내린다. */
    public void hide() {
        serverRequest++;   // 진행 중인 구글 찾기 결과는 버린다
        behavior.setState(BottomSheetBehavior.STATE_HIDDEN);
    }

    public boolean isShowing() {
        return behavior.getState() != BottomSheetBehavior.STATE_HIDDEN;
    }

    /** 주소("지도 보기 ↗")를 눌렀을 때 지도 화면이 할 일 (예: 카메라 이동) */
    public void setOnShowOnMap(@Nullable CafeAction action) {
        onShowOnMap = action;
    }

    /** "이 카페 기록하기"를 눌렀을 때 할 일 (기록 화면 담당과 연결) */
    public void setOnRecordCafe(@Nullable CafeAction action) {
        onRecordCafe = action;
    }

    /** 시트가 완전히 내려갔을 때 할 일 (예: 선택된 핀 해제) */
    public void setOnHidden(@Nullable Runnable action) {
        onHidden = action;
    }

    // ----- 우리 데이터로 화면 채우기 -----

    private void bind(Cafe cafe) {
        this.cafe = cafe;
        this.googlePlace = null;
        this.recordedMenus = null;
        this.saveCount = 0;
        this.serverRecordCount = -1;
        this.topRecordedLine = null;
        // 더미 카페는 더미 값을 "우리 기록"으로 본다. 구글 카페는 서버 응답을 기다린다
        boolean dummy = !GooglePlaceLoader.isGooglePlaceId(cafe.getPlaceId());
        this.recordRatingAvg = dummy && cafe.getRating() > 0 ? Double.valueOf(cafe.getRating()) : null;
        this.recordRatingCount = dummy && cafe.getRating() > 0 ? Math.max(1, cafe.getRecordCount()) : 0;
        this.menuExpanded = false;

        // 카페 소개: 구글 카페처럼 소개가 없으면 줄을 빼서 이름 아래가 비어 보이지 않게
        String description = cafe.getDescription();
        TextView descriptionView = sheet.findViewById(R.id.tv_cafe_description);
        descriptionView.setText(description == null ? "" : description);
        descriptionView.setVisibility(description == null || description.trim().isEmpty() ? View.GONE : View.VISIBLE);
        sheet.findViewById(R.id.view_cafe_featured)
                .setVisibility(cafe.isFeatured() ? View.VISIBLE : View.GONE);
        setText(R.id.tv_cafe_counts, String.format(Locale.KOREA, "기록 %,d개 · 저장 %,d",
                cafe.getRecordCount(), cafe.getSaveCount()));
        showTransit(cafe);
        tabs[2].setText(String.format(Locale.KOREA, "기록 %,d", cafe.getRecordCount()));

        // 구글 정보가 오기 전까지는 우리 데이터로 표시
        showPlaceInfo();

        photoAuthors.clear();
        photoAdapter.submit(cafe.getPhotoResIds());
        photoList.scrollToPosition(0);
        updatePhotoCounter(0);
        bindPeekPhoto(null);
        bindPeekDessert();
        remeasurePeek();
        bindMenus();
        bindRecords(cafe.getRecords());
        updateBookmarkIcons();
        selectTab(0, false);
    }

    /**
     * 이름·주소·영업시간·평점·전화·웹사이트 표시.
     * 구글 정보가 있으면 구글 값을, 없으면 우리 데이터를 쓴다.
     */
    private void showPlaceInfo() {
        if (cafe == null) return;
        GooglePlaceLoader.GooglePlace g = googlePlace;

        String name = g != null && g.name != null ? g.name : cafe.getName();
        String address = g != null && g.address != null ? g.address : cafe.getAddress();
        // 구글 카페는 구글 응답이 오기 전까지 영업 여부를 모르므로 표시하지 않는다.
        Boolean openNow = g != null ? g.openNow
                : GooglePlaceLoader.isGooglePlaceId(cafe.getPlaceId()) ? null
                : Boolean.valueOf(cafe.isOpenNow());
        String phone = g != null && g.phone != null ? g.phone : cafe.getPhone();
        String website = g != null && g.website != null ? g.website.toString() : cafe.getWebsite();

        // 이름·평점·영업 상태
        setText(R.id.tv_peek_name, name);
        bindStatusChip(sheet.findViewById(R.id.tv_peek_status), openNow);
        setText(R.id.tv_cafe_name, name);
        bindStatusChip(sheet.findViewById(R.id.tv_cafe_status), openNow);
        bindStatusChip(sheet.findViewById(R.id.tv_info_open_status), openNow);
        bindNextOpenLine(openNow, g != null ? g.nextChangeText() : null);
        bindRatings();
        bindPeekDistance();

        // 주소·영업시간 (메뉴 탭 요약 카드 + 카페 정보 탭)
        setText(R.id.tv_cafe_address, address + " · 지도 보기 ↗");
        setText(R.id.tv_info_address, address + " · 지도 보기 ↗");
        String shortHours = cafe.getOpeningHours() == null ? "영업시간 정보 없음" : cafe.getOpeningHours();
        setText(R.id.tv_cafe_hours, g != null && !g.weekdayHours.isEmpty() ? todayHours(g.weekdayHours) : shortHours);
        setText(R.id.tv_info_weekly_hours, g != null && !g.weekdayHours.isEmpty()
                ? TextUtils.join("\n", g.weekdayHours) : shortHours);

        // 전화·웹사이트
        setText(R.id.tv_info_phone, phone != null ? phone : "전화번호 정보 없음");
        setText(R.id.tv_info_website, website != null ? website : "웹사이트 정보 없음");
        sheet.findViewById(R.id.row_info_phone).setEnabled(phone != null);
        sheet.findViewById(R.id.action_call).setAlpha(phone != null ? 1f : 0.4f); // 번호 없으면 흐리게
        sheet.findViewById(R.id.row_info_website).setEnabled(website != null);

        // 구글 평점·출처는 구글 정보가 있을 때만
        int googleVisibility = g != null ? View.VISIBLE : View.GONE;
        sheet.findViewById(R.id.view_google_rating).setVisibility(googleVisibility);
        sheet.findViewById(R.id.tv_google_attribution).setVisibility(googleVisibility);
        if (g != null) {
            // 카페 정보 탭은 출처가 "구글"로 표시된 칸이라 항상 구글 별점
            String count = g.ratingCount != null
                    ? String.format(Locale.KOREA, " · 리뷰 %,d개", g.ratingCount) : "";
            String googleText = g.rating != null ? String.format(Locale.KOREA, "%.1f", g.rating) : "평점 없음";
            setText(R.id.tv_info_google_rating, "★ " + googleText + count);
        }
    }

    /**
     * 카페 정보 탭 영업시간 위 한 줄: "영업 종료 · 오전 10:00에 영업 시작"
     * 영업 종료는 앱 포인트 색(primary)으로 눈에 띄게, 영업 중은 초록.
     * 구글 영업 구간이 없으면 줄을 숨기고 기존 칩만 보여준다.
     */
    private void bindNextOpenLine(@Nullable Boolean openNow, @Nullable String nextChange) {
        View row = sheet.findViewById(R.id.row_info_next_open);
        TextView chip = sheet.findViewById(R.id.tv_info_open_status);
        if (nextChange == null) {
            row.setVisibility(View.GONE);
            return;
        }
        SpannableStringBuilder line = new SpannableStringBuilder();
        if ("24시간 영업".equals(nextChange)) {
            appendColored(line, "영업 중", R.color.status_open_text);
            line.append(" · 24시간 영업");
        } else {
            boolean open = nextChange.endsWith("영업 종료") || Boolean.TRUE.equals(openNow);
            appendColored(line, open ? "영업 중" : "영업 종료",
                    open ? R.color.status_open_text : R.color.primary);
            line.append(" · ").append(nextChange);
        }
        ((TextView) sheet.findViewById(R.id.tv_info_next_open)).setText(line);
        int iconColor = context.getColor(nextChange.endsWith("영업 시작")
                ? R.color.primary : R.color.status_open_text);
        androidx.core.widget.ImageViewCompat.setImageTintList(sheet.findViewById(R.id.iv_info_next_open),
                android.content.res.ColorStateList.valueOf(iconColor));
        row.setVisibility(View.VISIBLE);
        chip.setVisibility(View.GONE); // 같은 내용이 줄에 있으니 제목 옆 칩은 숨김
    }

    private void appendColored(SpannableStringBuilder builder, String text, int colorRes) {
        int start = builder.length();
        builder.append(text);
        builder.setSpan(new ForegroundColorSpan(context.getColor(colorRes)), start, builder.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        builder.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start,
                builder.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    /** 영업 상태 칩: 영업 중(초록) / 영업 종료(회색) / 정보 없음(숨김) */
    private void bindStatusChip(TextView chip, @Nullable Boolean openNow) {
        if (openNow == null) {
            chip.setVisibility(View.GONE);
            return;
        }
        chip.setVisibility(View.VISIBLE);
        chip.setText(openNow ? "영업 중" : "영업 종료");
        chip.setTextColor(context.getColor(openNow ? R.color.status_open_text : R.color.text_secondary));
        chip.setBackgroundResource(openNow ? R.drawable.bg_status_open : R.drawable.bg_status_closed);
    }

    // ----- 접힌 카드 -----

    /**
     * 별점 표시 규칙 (접힌 카드 + 전체 상세 이름 아래)
     * - 디저트립 별점 기록이 1개 이상: 기록 별점 평균 (메인색)   예) ★ 4.8 · 기록 12
     * - 별점 기록이 0개: 구글 별점 (회색, "구글" 표시)          예) 구글 ★ 4.5 · 리뷰 126
     * - 둘 다 없음: "아직 별점이 없어요"
     */
    private void bindRatings() {
        TextView peekRating = sheet.findViewById(R.id.tv_peek_rating);
        TextView detailRating = sheet.findViewById(R.id.tv_cafe_rating);
        GooglePlaceLoader.GooglePlace g = googlePlace;

        String peekText;
        String detailText;
        int color;
        if (recordRatingCount > 0 && recordRatingAvg != null) {
            String avg = String.format(Locale.KOREA, "%.1f", recordRatingAvg);
            peekText = String.format(Locale.KOREA, "★ %s  ·  기록 %,d", avg, recordRatingCount);
            detailText = "★ " + avg;
            color = R.color.primary;
        } else if (g != null && g.rating != null) {
            String avg = String.format(Locale.KOREA, "%.1f", g.rating);
            peekText = "구글 ★ " + avg + (g.ratingCount != null
                    ? String.format(Locale.KOREA, "  ·  리뷰 %,d", g.ratingCount) : "");
            detailText = "구글 ★ " + avg;
            color = R.color.text_secondary;
        } else {
            peekText = "아직 별점이 없어요";
            detailText = "별점 없음";
            color = R.color.text_secondary;
        }
        peekRating.setText(peekText);
        peekRating.setTextColor(context.getColor(color));
        detailRating.setText(detailText);
    }

    /** 내 위치 → 카페 "도보 4분 · 280m". 위치를 모르면 숨긴다. */
    private void bindPeekDistance() {
        TextView view = sheet.findViewById(R.id.tv_peek_distance);
        android.location.Location me = lastKnownLocation();
        if (cafe == null || me == null || (cafe.getLatitude() == 0 && cafe.getLongitude() == 0)) {
            view.setVisibility(View.GONE);
            return;
        }
        float[] d = new float[1];
        android.location.Location.distanceBetween(me.getLatitude(), me.getLongitude(),
                cafe.getLatitude(), cafe.getLongitude(), d);
        int meters = Math.round(d[0]);
        String text;
        if (meters > 3000) {
            text = String.format(Locale.KOREA, "%.1fkm", meters / 1000f); // 너무 멀면 거리만
        } else {
            // 직선거리에 우회분(1.3배)을 더해 분당 70m로 걷는다고 가정한 추정치
            int minutes = Math.max(1, Math.round(meters * 1.3f / 70f));
            String distance = meters >= 1000 ? String.format(Locale.KOREA, "%.1fkm", meters / 1000f)
                    : (Math.round(meters / 10f) * 10) + "m";
            text = "도보 " + minutes + "분 · " + distance;
        }
        view.setText(text);
        view.setVisibility(View.VISIBLE);
    }

    /** 위치 권한이 있을 때만 마지막으로 알려진 위치 (지도 화면과 같은 방식) */
    @Nullable
    private android.location.Location lastKnownLocation() {
        boolean fine = androidx.core.content.ContextCompat.checkSelfPermission(context,
                android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED;
        boolean coarse = androidx.core.content.ContextCompat.checkSelfPermission(context,
                android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED;
        if (!fine && !coarse) return null;
        android.location.LocationManager lm =
                (android.location.LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) return null;
        android.location.Location best = null;
        try {
            for (String provider : lm.getProviders(true)) {
                android.location.Location l = lm.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
        } catch (SecurityException ignored) {
            return null;
        }
        return best;
    }

    /**
     * 대표 디저트 줄.
     * 1) 이 카페에서 스티커로 기록된 디저트가 있으면 가장 많이 기록된 것
     * 2) 우리 메뉴가 있으면 첫 메뉴와 가격
     * 3) 둘 다 없으면 내 도감 상태에 따른 멘트
     */
    private void bindPeekDessert() {
        TextView view = sheet.findViewById(R.id.tv_peek_dessert);
        if (cafe == null) return;
        if (topRecordedLine != null) {
            view.setText(topRecordedLine);
            return;
        }
        List<MenuItem> menus = cafe.getMenus();
        if (menus != null && !menus.isEmpty()) {
            MenuItem first = menus.get(0);
            view.setText(first.getPrice() > 0
                    ? String.format(Locale.KOREA, "%s · %,d원", first.getName(), first.getPrice())
                    : first.getName());
            return;
        }
        view.setText(MESSAGE_FIRST_RECORDER); // 도감 상태를 받기 전 기본 멘트
        String placeId = cafe.getPlaceId();
        CafeDessertRepository.loadMyStickerStats(context, stats -> {
            if (cafe == null || !placeId.equals(cafe.getPlaceId()) || topRecordedLine != null) return;
            view.setText(emptyCafeMessage(stats));
            remeasurePeek();
        });
    }

    static final String MESSAGE_FIRST_TRIP = "달콤한 첫 여행을 시작해 보세요!";
    static final String MESSAGE_FIRST_RECORDER = "이 카페의 첫 기록자가 되어 보세요!";

    /**
     * 이 카페에 아직 스티커가 없을 때 멘트 (내 도감 스티커 수 기준)
     * - 0개: 첫 여행 / 1~3개: 첫 기록자 / 4개 이상: 다음 레벨까지 남은 개수
     * - 로그인 전·서버 오류(stats == null): 첫 기록자
     */
    static String emptyCafeMessage(@Nullable CafeDessertRepository.MyStickerStats stats) {
        if (stats == null) return MESSAGE_FIRST_RECORDER;
        if (stats.totalStickerCount <= 0) return MESSAGE_FIRST_TRIP;
        if (stats.totalStickerCount < 4 || stats.remainingStickerCount <= 0) return MESSAGE_FIRST_RECORDER;
        return "다음 레벨까지 스티커 " + stats.remainingStickerCount + "개! 여기서 채워 볼까요?";
    }

    /** 대표 사진: 우리 사진 첫 장, 없으면 빈 칸 (구글 사진이 오면 loadGooglePhotos에서 채움) */
    private void bindPeekPhoto(@Nullable Uri googlePhoto) {
        ImageView photo = sheet.findViewById(R.id.iv_peek_photo);
        if (googlePhoto != null) {
            Glide.with(photo).load(googlePhoto).centerCrop().into(photo);
            return;
        }
        Glide.with(photo).clear(photo);
        List<Integer> ours = cafe == null ? null : cafe.getPhotoResIds();
        if (ours != null && !ours.isEmpty() && ours.get(0) != 0) {
            photo.setImageResource(ours.get(0));
        } else {
            photo.setImageDrawable(null);
        }
    }

    /** 카드 내용(멘트 줄 수 등)이 바뀌면 접힌 높이를 카드 높이에 다시 맞춘다. */
    private void remeasurePeek() {
        peek.post(() -> {
            int height = peek.getHeight();
            if (height > 0) behavior.setPeekHeight(height);
        });
    }

    /** 구글 요일별 영업시간(월요일부터 7줄)에서 오늘 줄만 고른다. */
    private String todayHours(List<String> weekdayHours) {
        int day = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK); // 일=1 … 토=7
        int index = (day + 5) % 7; // 월=0 … 일=6
        return index < weekdayHours.size() ? "오늘 " + weekdayHours.get(index) : weekdayHours.get(0);
    }

    // ----- 구글 장소 정보 -----

    private void loadGooglePlace(String placeId) {
        TextView status = sheet.findViewById(R.id.tv_google_status);
        if (!GooglePlaceLoader.isGooglePlaceId(placeId)) {
            status.setVisibility(View.GONE); // 더미 카페: 우리 데이터만 표시
            return;
        }
        status.setText("구글에서 정보를 불러오는 중이에요…");
        status.setVisibility(View.VISIBLE);

        GooglePlaceLoader.load(context, placeId, new GooglePlaceLoader.Callback() {
            @Override
            public void onLoaded(@NonNull GooglePlaceLoader.GooglePlace place) {
                // 응답 전에 다른 핀을 눌렀으면 무시
                if (cafe == null || !place.placeId.equals(cafe.getPlaceId())) return;
                googlePlace = place;
                status.setVisibility(View.GONE);
                showPlaceInfo();
                loadGooglePhotos(place);
            }

            @Override
            public void onFailed(@NonNull String reason) {
                if (cafe == null || !placeId.equals(cafe.getPlaceId())) return;
                status.setText(reason + "\n저장된 정보를 대신 보여드려요.");
                status.setVisibility(View.VISIBLE);
            }
        });
    }

    /** 우리 사진이 없는 카페만 구글 사진(최대 5장)으로 채운다. */
    private void loadGooglePhotos(GooglePlaceLoader.GooglePlace place) {
        if (cafe == null || !place.hasPhotos()) return;
        List<Integer> ours = cafe.getPhotoResIds();
        if (ours != null && !ours.isEmpty()) return;

        GooglePlaceLoader.loadPhotos(context, place, photos -> {
            // 응답 전에 다른 핀을 눌렀으면 무시
            if (cafe == null || !place.placeId.equals(cafe.getPlaceId()) || photos.isEmpty()) return;
            List<Uri> uris = new java.util.ArrayList<>();
            photoAuthors.clear();
            for (GooglePlaceLoader.GooglePhoto photo : photos) {
                uris.add(photo.uri);
                photoAuthors.add(photo.author);
            }
            photoAdapter.submitUris(uris);
            photoList.scrollToPosition(0);
            updatePhotoCounter(0);
            bindPeekPhoto(uris.get(0));
        });
    }

    // ----- 가까운 지하철역 -----

    private static final String TRANSIT_PLACEHOLDER = "교통 정보 준비 중";

    /**
     * 교통 정보: 우리 데이터에 있으면 그대로, 없으면 구글로 가장 가까운 지하철역을 찾아
     * "○○역 약 450m · 도보 7분"으로 보여준다. 1.5km 안에 역이 없으면 줄을 숨긴다.
     */
    private void showTransit(Cafe target) {
        String ours = target.getTransitInfo();
        if (ours != null && !ours.isEmpty() && !TRANSIT_PLACEHOLDER.equals(ours)) {
            setTransitText(ours);
            return;
        }
        setTransitText(null); // 찾는 동안은 숨김
        if (target.getLatitude() == 0 && target.getLongitude() == 0) return;

        String placeId = target.getPlaceId();
        GoogleCafeSearch.findNearestStation(context, placeId,
                new com.google.android.gms.maps.model.LatLng(target.getLatitude(), target.getLongitude()),
                station -> {
                    // 응답 전에 다른 핀을 눌렀으면 무시
                    if (cafe == null || !placeId.equals(cafe.getPlaceId())) return;
                    setTransitText(station == null ? null : station.label());
                });
    }

    /** 메뉴 탭 방문 정보 카드와 정보 탭의 교통 줄을 함께 바꾼다. null이면 두 줄 모두 숨김 */
    private void setTransitText(@Nullable String text) {
        for (int id : new int[]{R.id.tv_cafe_transit, R.id.tv_info_transit}) {
            TextView view = sheet.findViewById(id);
            View row = (View) view.getParent();
            row.setVisibility(text == null ? View.GONE : View.VISIBLE);
            view.setText(text == null ? "" : text);
        }
    }

    // ----- 이 카페에서 기록된 디저트 (우리 서버) -----

    /**
     * 구글은 메뉴를 주지 않으므로, 사용자들이 이 카페에서 기록한 디저트를 서버에서 받아
     * "디저트 목록"에 보여준다. 많이 기록된 순서는 서버가 정한다.
     */
    private void loadRecordedDesserts(String placeId) {
        if (!GooglePlaceLoader.isGooglePlaceId(placeId)) return; // 더미 카페는 더미 메뉴 그대로
        CafeDessertRepository.load(context, placeId, new CafeDessertRepository.Listener() {
            @Override
            public void onLoaded(@NonNull CafeDessertsDto result) {
                if (cafe == null || !placeId.equals(cafe.getPlaceId())) return;
                List<MenuItem> items = new java.util.ArrayList<>();
                for (CafeDessertsDto.Item d : result.desserts) {
                    if (d.dessertName == null || d.dessertName.isEmpty()) continue;
                    String subtitle = String.format(Locale.KOREA, "기록 %,d개", d.recordCount);
                    if (d.averageRating != null) {
                        subtitle += String.format(Locale.KOREA, " · ★%.1f", d.averageRating);
                    }
                    items.add(MenuItem.recorded(d.dessertName, d.category, d.stickerUrl, subtitle));
                }
                recordedMenus = items;
                menuExpanded = false;
                bindMenus();
                recordRatingAvg = result.cafeAverageRating;
                recordRatingCount = result.cafeRatingCount;
                bindRatings();
                if (result.bookmarked) bookmarkedIds.add(placeId);
                else bookmarkedIds.remove(placeId);
                saveCount = result.saveCount;
                updateBookmarkIcons();
                bindServerCounts(result.recordCount);
                bindServerRecords(result.records);
                if (!result.desserts.isEmpty() && result.desserts.get(0).dessertName != null
                        && !result.desserts.get(0).dessertName.isEmpty()) {
                    CafeDessertsDto.Item top = result.desserts.get(0);
                    topRecordedLine = String.format(Locale.KOREA, "%s · 기록 %,d개", top.dessertName, top.recordCount);
                    bindPeekDessert();
                    remeasurePeek();
                }
            }

            @Override
            public void onFailed() {
                // 서버 API가 아직 없거나 연결 실패: 디저트 목록은 숨긴 채로 둔다
            }
        });
    }

    // ----- 메뉴 (대표 2개 ↔ 전체) -----

    private void bindMenus() {
        menuGrid.removeAllViews();
        List<MenuItem> menus = recordedMenus != null && !recordedMenus.isEmpty()
                ? recordedMenus : cafe == null ? null : cafe.getMenus();
        View menuEmpty = sheet.findViewById(R.id.menu_empty);
        if (menus == null || menus.isEmpty()) {
            // 아직 기록된 디저트가 없는 카페: 섹션은 남기고 빈 상태 카드로 첫 기록 유도
            allMenuButton.setVisibility(View.GONE);
            menuGrid.setVisibility(View.GONE);
            menuEmpty.setVisibility(View.VISIBLE);
            return;
        }
        menuEmpty.setVisibility(View.GONE);
        menuGrid.setVisibility(View.VISIBLE);
        allMenuButton.setVisibility(menus.size() > MENU_PREVIEW_COUNT ? View.VISIBLE : View.GONE);
        allMenuButton.setText(menuExpanded ? "접기 ↑" : "메뉴 전체 →");

        int count = menuExpanded ? menus.size() : Math.min(MENU_PREVIEW_COUNT, menus.size());
        LayoutInflater inflater = LayoutInflater.from(context);
        LinearLayout row = null;
        for (int i = 0; i < count; i++) {
            if (i % MENU_COLUMNS == 0) {
                row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) rowParams.topMargin = dp(MENU_ROW_GAP_DP);
                menuGrid.addView(row, rowParams);
            }
            row.addView(inflateMenuItem(inflater, row, menus.get(i), i % MENU_COLUMNS > 0));
        }
        // 마지막 줄이 1개면 빈 칸을 채워 카드 폭 유지
        if (row != null && count % MENU_COLUMNS != 0) {
            View filler = inflateMenuItem(inflater, row, null, true);
            filler.setVisibility(View.INVISIBLE);
            row.addView(filler);
        }
    }

    private View inflateMenuItem(LayoutInflater inflater, ViewGroup parent,
                                 @Nullable MenuItem menu, boolean withGap) {
        View item = inflater.inflate(R.layout.item_cafe_menu, parent, false);
        if (withGap) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) item.getLayoutParams();
            lp.setMarginStart(dp(MENU_GAP_DP));
            item.setLayoutParams(lp);
        }
        if (menu == null) return item;

        ((TextView) item.findViewById(R.id.tv_menu_name)).setText(menu.getName());
        ((TextView) item.findViewById(R.id.tv_menu_price)).setText(menu.getSubtitle() != null
                ? menu.getSubtitle() : String.format(Locale.KOREA, "%,d원", menu.getPrice()));
        TextView badge = item.findViewById(R.id.tv_menu_badge);
        boolean hasBadge = menu.getBadge() != null && !menu.getBadge().isEmpty();
        badge.setVisibility(hasBadge ? View.VISIBLE : View.GONE);
        if (hasBadge) badge.setText(menu.getBadge());
        ImageView image = item.findViewById(R.id.iv_menu_image);
        if (menu.getImageUrl() != null) {
            // 스티커(누끼)는 잘리지 않게 전체가 보이도록
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            Glide.with(image).load(menu.getImageUrl()).into(image);
        } else {
            setImage(image, menu.getImageRes());
        }
        return item;
    }

    // ----- 기록 -----

    private void bindRecords(@Nullable List<CafeRecord> records) {
        recordsList.removeAllViews();
        boolean empty = records == null || records.isEmpty();
        sheet.findViewById(R.id.tv_records_empty).setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) return;
        LayoutInflater inflater = LayoutInflater.from(context);
        for (CafeRecord record : records) {
            View item = inflater.inflate(R.layout.item_cafe_record, recordsList, false);
            ((TextView) item.findViewById(R.id.tv_record_nickname)).setText(record.getNickname());
            ((TextView) item.findViewById(R.id.tv_record_date)).setText(record.getDate());
            ((TextView) item.findViewById(R.id.tv_record_dessert)).setText(record.getDessertName());
            ((TextView) item.findViewById(R.id.tv_record_content)).setText(record.getContent());
            setImage(item.findViewById(R.id.iv_record_sticker), record.getStickerRes());
            recordsList.addView(item);
        }
    }

    /** 구글 카페: 기록 수·저장 수를 서버 값으로 */
    private void bindServerCounts(int recordCount) {
        serverRecordCount = recordCount;
        setText(R.id.tv_cafe_counts, String.format(Locale.KOREA, "기록 %,d개 · 저장 %,d", recordCount, saveCount));
        tabs[2].setText(String.format(Locale.KOREA, "기록 %,d", recordCount));
    }

    /** 구글 카페의 기록 탭: 이 카페로 공유된 커뮤니티 게시글 */
    private void bindServerRecords(@Nullable List<CafeDessertsDto.Record> records) {
        recordsList.removeAllViews();
        boolean empty = records == null || records.isEmpty();
        sheet.findViewById(R.id.tv_records_empty).setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) return;
        LayoutInflater inflater = LayoutInflater.from(context);
        for (CafeDessertsDto.Record r : records) {
            View item = inflater.inflate(R.layout.item_cafe_record, recordsList, false);
            ((TextView) item.findViewById(R.id.tv_record_nickname)).setText(r.userName == null ? "" : r.userName);
            String date = r.visitDate == null ? "" : r.visitDate.replace('-', '.');
            ((TextView) item.findViewById(R.id.tv_record_date)).setText(date);
            String title = r.title == null ? "" : r.title;
            if (r.rating != null && r.rating > 0) title += String.format(Locale.KOREA, "  ★%.1f", r.rating);
            ((TextView) item.findViewById(R.id.tv_record_dessert)).setText(title);
            TextView content = item.findViewById(R.id.tv_record_content);
            boolean noText = r.text == null || r.text.trim().isEmpty();
            content.setText(noText ? "" : r.text.trim());
            content.setVisibility(noText ? View.GONE : View.VISIBLE);
            ImageView sticker = item.findViewById(R.id.iv_record_sticker);
            sticker.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (r.stickerUrl != null) Glide.with(sticker).load(r.stickerUrl).into(sticker);
            else sticker.setImageDrawable(null);
            recordsList.addView(item);
        }
    }

    private void setImage(ImageView image, int res) {
        if (res != 0) {
            image.setImageResource(res);
        } else {
            image.setImageDrawable(null);
        }
    }

    private void setText(int viewId, @Nullable CharSequence text) {
        ((TextView) sheet.findViewById(viewId)).setText(text == null ? "" : text);
    }

    // ----- 화면 구성 -----

    private void setUpPhotoList() {
        photoList.setLayoutManager(
                new LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false));
        photoList.setAdapter(photoAdapter);
        photoList.setNestedScrollingEnabled(false); // 세로로 끌 때 시트가 움직이도록
        photoList.setOnFlingListener(null);
        photoSnapHelper.attachToRecyclerView(photoList);
        photoList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState != RecyclerView.SCROLL_STATE_IDLE) return;
                View snapped = photoSnapHelper.findSnapView(recyclerView.getLayoutManager());
                if (snapped != null) {
                    updatePhotoCounter(recyclerView.getChildAdapterPosition(snapped));
                }
            }
        });
    }

    private void updatePhotoCounter(int position) {
        int total = photoAdapter.getItemCount();
        photoCounter.setVisibility(total > 1 ? View.VISIBLE : View.GONE);
        photoCounter.setText(String.format(Locale.KOREA, "%d / %d", position + 1, total));

        // 구글 사진 출처 (Google 약관상 사진과 함께 표시해야 함)
        TextView attribution = sheet.findViewById(R.id.tv_photo_attribution);
        String author = position >= 0 && position < photoAuthors.size() ? photoAuthors.get(position) : null;
        if (author != null) {
            attribution.setText("사진: " + author + " · Google");
            attribution.setVisibility(View.VISIBLE);
        } else if (!photoAuthors.isEmpty()) {
            attribution.setText("사진: Google");
            attribution.setVisibility(View.VISIBLE);
        } else {
            attribution.setVisibility(View.GONE);
        }
    }

    private void setUpTabs() {
        tabTypeface = tabs[1].getTypeface(); // "카페 정보" 탭은 처음에 보통 굵기
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            tabs[i].setOnClickListener(v -> selectTab(index, true));
        }
    }

    /**
     * 탭 선택: 아래 내용이 해당 탭 내용으로 바뀐다.
     * Figma 탭 스타일: 선택 = 굵게 + 메인색, 나머지 = 보통 + 회색
     */
    private void selectTab(int index, boolean byUser) {
        for (int i = 0; i < tabs.length; i++) {
            boolean selected = i == index;
            tabs[i].setTextColor(context.getColor(selected ? R.color.primary : R.color.text_secondary));
            tabs[i].setTypeface(tabTypeface, selected ? Typeface.BOLD : Typeface.NORMAL);
            tabPages[i].setVisibility(selected ? View.VISIBLE : View.GONE);
        }
        if (!byUser) return;

        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        // 탭보다 아래까지 내려가 있었다면, 바뀐 내용이 처음부터 보이도록 탭 위치로 올린다.
        scroll.post(() -> {
            int tabTop = tabRow.getTop() + ((View) tabRow.getParent()).getTop();
            if (scroll.getScrollY() > tabTop) scroll.smoothScrollTo(0, Math.max(0, tabTop - dp(12)));
        });
    }

    private void setUpClicks() {
        // 요약 부분을 누르면 펼치기
        peek.setOnClickListener(v -> behavior.setState(BottomSheetBehavior.STATE_EXPANDED));
        sheet.findViewById(R.id.btn_sheet_back).setOnClickListener(v ->
                behavior.setState(BottomSheetBehavior.STATE_COLLAPSED));

        View.OnClickListener share = v -> shareCafe();
        sheet.findViewById(R.id.btn_sheet_share).setOnClickListener(share);

        View.OnClickListener bookmark = v -> toggleBookmark();
        bookmarkButton.setOnClickListener(bookmark);

        View.OnClickListener record = v -> {
            if (cafe == null) return;
            if (onRecordCafe != null) {
                onRecordCafe.run(cafe);
            } else {
                Toast.makeText(context, "기록하기는 곧 연결될 예정이에요.", Toast.LENGTH_SHORT).show();
            }
        };
        sheet.findViewById(R.id.btn_record_cafe).setOnClickListener(record);
        sheet.findViewById(R.id.menu_empty).setOnClickListener(record); // 디저트 목록 빈 상태 → 기록하기

        View.OnClickListener showOnMap = v -> {
            if (cafe == null) return;
            behavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
            if (onShowOnMap != null) onShowOnMap.run(cafe);
        };
        sheet.findViewById(R.id.row_cafe_address).setOnClickListener(showOnMap);
        sheet.findViewById(R.id.row_info_address).setOnClickListener(showOnMap);

        // 메뉴 전체 펼치기 / 접기
        allMenuButton.setOnClickListener(v -> {
            menuExpanded = !menuExpanded;
            bindMenus();
        });

        // 전화: 전화 앱에 번호만 채워서 연다 (바로 걸지 않음)
        sheet.findViewById(R.id.row_info_phone).setOnClickListener(v -> dialCafe());
        sheet.findViewById(R.id.row_info_website).setOnClickListener(v -> {
            String site = googlePlace != null && googlePlace.website != null ? googlePlace.website.toString()
                    : cafe != null ? cafe.getWebsite() : null;
            if (site != null) openUri(Uri.parse(site), Intent.ACTION_VIEW);
        });
        sheet.findViewById(R.id.btn_open_google_maps).setOnClickListener(v -> {
            if (googlePlace != null) openUri(googlePlace.mapsUri(), Intent.ACTION_VIEW);
        });

        // 전체 상세의 빠른 동작: 경로 · 시작 · 통화 · 공유
        sheet.findViewById(R.id.action_directions).setOnClickListener(v -> openDirections(false));
        sheet.findViewById(R.id.action_start).setOnClickListener(v -> openDirections(true));
        sheet.findViewById(R.id.action_call).setOnClickListener(v -> dialCafe());
        sheet.findViewById(R.id.action_share).setOnClickListener(share);
    }

    /**
     * 구글 지도 앱(없으면 웹)으로 이 카페까지 길찾기.
     * navigate = true 이면 경로 확인 없이 바로 안내를 시작한다 ("시작" 버튼).
     */
    private void openDirections(boolean navigate) {
        if (cafe == null) return;
        StringBuilder url = new StringBuilder("https://www.google.com/maps/dir/?api=1&destination=")
                .append(cafe.getLatitude()).append(',').append(cafe.getLongitude());
        if (GooglePlaceLoader.isGooglePlaceId(cafe.getPlaceId())) {
            url.append("&destination_place_id=").append(Uri.encode(cafe.getPlaceId()));
        }
        if (navigate) url.append("&dir_action=navigate");
        openUri(Uri.parse(url.toString()), Intent.ACTION_VIEW);
    }

    @Nullable
    private String currentPhone() {
        if (googlePlace != null && googlePlace.phone != null) return googlePlace.phone;
        return cafe != null ? cafe.getPhone() : null;
    }

    /** 전화 앱에 번호만 채워서 연다 (바로 걸지 않음) */
    private void dialCafe() {
        String phone = currentPhone();
        if (phone == null) {
            Toast.makeText(context, "등록된 전화번호가 없어요.", Toast.LENGTH_SHORT).show();
            return;
        }
        openUri(Uri.parse("tel:" + phone.replace(" ", "")), Intent.ACTION_DIAL);
    }

    private void openUri(Uri uri, String action) {
        try {
            context.startActivity(new Intent(action, uri));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, "열 수 있는 앱이 없어요.", Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleBookmark() {
        if (cafe == null || bookmarkBusy) return;
        final Cafe target = cafe;
        final String id = target.getPlaceId();
        final boolean save = !bookmarkedIds.contains(id);
        if (!GooglePlaceLoader.isGooglePlaceId(id)) {
            // 예시 카페: 서버에 없는 카페라 앱 실행 중에만 기억
            if (save) bookmarkedIds.add(id); else bookmarkedIds.remove(id);
            updateBookmarkIcons();
            Toast.makeText(context, save ? "북마크에 저장했어요" : "북마크를 해제했어요", Toast.LENGTH_SHORT).show();
            return;
        }
        // 먼저 아이콘을 바꾸고, 실패하면 되돌린다
        if (save) bookmarkedIds.add(id); else bookmarkedIds.remove(id);
        updateBookmarkIcons();
        bookmarkBusy = true;
        GoogleCafeLinkRepository.Result<GoogleCafeLinkRepository.BookmarkResult> done =
                new GoogleCafeLinkRepository.Result<GoogleCafeLinkRepository.BookmarkResult>() {
                    @Override public void onSuccess(@NonNull GoogleCafeLinkRepository.BookmarkResult r) {
                        bookmarkBusy = false;
                        CafeDessertRepository.invalidate(id);   // 다음에 열 때 저장 상태·수를 새로
                        if (cafe != target) return;
                        saveCount = r.saveCount;
                        if (serverRecordCount >= 0) bindServerCounts(serverRecordCount);
                        Toast.makeText(context, save ? "저장한 카페에 추가했어요" : "저장을 해제했어요",
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override public void onFailed(@NonNull String message) {
                        bookmarkBusy = false;
                        if (save) bookmarkedIds.remove(id); else bookmarkedIds.add(id);
                        if (cafe == target) updateBookmarkIcons();
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
                    }
                };
        GoogleCafeLinkRepository links = new GoogleCafeLinkRepository(context);
        if (save) {
            links.addBookmark(id, target.getName(), target.getAddress(),
                    target.getLatitude(), target.getLongitude(), done);
        } else {
            links.removeBookmark(id, done);
        }
    }

    /** Figma: 저장된 카페 = bookmark-check 아이콘 */
    private void updateBookmarkIcons() {
        boolean saved = cafe != null && bookmarkedIds.contains(cafe.getPlaceId());
        int icon = saved ? R.drawable.ic_bookmark_check : R.drawable.ic_bookmark;
        bookmarkButton.setImageResource(icon);
    }

    private void shareCafe() {
        if (cafe == null) return;
        String name = googlePlace != null && googlePlace.name != null ? googlePlace.name : cafe.getName();
        String address = googlePlace != null && googlePlace.address != null ? googlePlace.address : cafe.getAddress();
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, name + "\n" + address + "\n디저트립에서 발견한 카페예요!");
        context.startActivity(Intent.createChooser(send, "카페 공유하기"));
    }

    // ----- 끌어올리는 정도에 따라 요약/상단 바 전환 -----

    /** progress: 0(요약) ~ 1(전체 상세) */
    private void applyProgress(float progress) {
        float peekAlpha = 1f - Math.min(1f, progress * 2.5f);
        peek.setAlpha(peekAlpha);
        peek.setVisibility(peekAlpha <= 0.01f ? View.INVISIBLE : View.VISIBLE);

        float toolbarAlpha = Math.max(0f, (progress - 0.6f) / 0.4f);
        toolbar.setAlpha(toolbarAlpha);
        toolbar.setVisibility(toolbarAlpha <= 0.01f ? View.INVISIBLE : View.VISIBLE);

        updateTopInset();
    }

    /** 시트가 화면 맨 위까지 올라가면 상태바에 가리지 않도록 여백을 준다. */
    private void updateTopInset() {
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(sheet);
        int statusBar = insets == null ? 0
                : insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
        int[] location = new int[2];
        sheet.getLocationInWindow(location);
        int overlap = Math.max(0, statusBar - location[1]);
        if (overlap == topOverlap) return;
        topOverlap = overlap;

        ViewGroup.LayoutParams params = toolbar.getLayoutParams();
        params.height = dp(TOOLBAR_HEIGHT_DP) + overlap;
        toolbar.setLayoutParams(params);
        toolbar.setPadding(toolbar.getPaddingLeft(), overlap,
                toolbar.getPaddingRight(), toolbar.getPaddingBottom());
        scroll.setPadding(0, dp(TOOLBAR_HEIGHT_DP) + overlap, 0, 0);
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
