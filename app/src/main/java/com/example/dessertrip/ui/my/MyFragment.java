package com.example.dessertrip.ui.my;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.example.dessertrip.R;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;
import com.example.dessertrip.ui.collect.data.ProfileDto;
import com.example.dessertrip.ui.community.PostDetailActivity;
import com.example.dessertrip.ui.community.PostWriteActivity;
import com.example.dessertrip.ui.record.RecordActivity;
import com.example.dessertrip.ui.settings.SettingsActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.example.dessertrip.ui.friend.FriendListActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 프로필(마이) 화면 (Figma "프로필" node 4315:1128). 담당: 배시온
 *
 * - 프로필·수치·레벨·최근 스티커: GET /api/v1/users/me/profile (도감 파트에 이미 있는 API)
 * - 내 게시물: 커뮤니티에 내가 쓴 글 GET /api/v1/posts?author={내 id} (커뮤니티 API가 합쳐져야 동작)
 * - 나의 기록: GET /api/v1/users/me/collection 에서 테이스팅 노트가 있는 것만
 * - 저장한 카페: 카페 북마크 API가 생기면 연결 (지금은 빈 안내)
 */
public class MyFragment extends Fragment {

    private static final int RECENT_STICKER_SLOTS = 3;
    private static final String NOTIFICATION_ACTIVITY =
            "com.example.dessertrip.ui.notification.NotificationActivity";

    private static final int TAB_POSTS = 0;
    private static final int TAB_RECORDS = 1;
    private static final int TAB_SAVED = 2;

    private View root;
    private MyRecordRepository records;
    private MyPostRepository posts;
    private final List<MyRecordRepository.Record> myRecords = new ArrayList<>();
    private final List<MyPostRepository.Post> myPosts = new ArrayList<>();
    private boolean postsLoaded;
    // 저장한 카페 (cafe_mark)
    private com.example.dessertrip.data.GoogleCafeLinkRepository cafeLinks;
    private final List<com.example.dessertrip.data.GoogleCafeLinkRepository.SavedCafe> savedCafes = new ArrayList<>();
    private boolean savedLoaded;
    @Nullable private String savedError;
    @Nullable private String postsError;
    private int selectedTab = TAB_POSTS;

    // 마이 탭은 들어올 때마다 새로 만들어져서(하단 탭 replace), 지난번 결과를 앱 실행 중에만 기억해 두고
    // 화면을 바로 채운 뒤 뒤에서 새로 받는다. 계정(토큰)이 바뀌면 쓰지 않는다.
    @Nullable private static String cacheOwner;
    @Nullable private static ProfileDto cachedProfile;
    @Nullable private static List<MyPostRepository.Post> cachedPosts;
    private static long cachedPostTotal;
    @Nullable private static List<MyRecordRepository.Record> cachedRecords;
    @Nullable private static List<com.example.dessertrip.data.GoogleCafeLinkRepository.SavedCafe> cachedSaved;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_my, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        root = view;
        records = new MyRecordRepository(requireContext());
        posts = new MyPostRepository(requireContext());
        cafeLinks = new com.example.dessertrip.data.GoogleCafeLinkRepository(requireContext());

        // 상태바 아래부터 내용이 시작되도록 (Figma: 상태바 아래 12dp)
        View content = view.findViewById(R.id.my_content);
        int baseTop = content.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.statusBars());
            v.setPadding(v.getPaddingLeft(), baseTop + bars.top, v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });

        view.findViewById(R.id.btn_my_notification).setOnClickListener(v -> openNotifications());
        view.findViewById(R.id.btn_my_settings).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SettingsActivity.class)));
        // 프로필 편집 (돌아오면 onResume 에서 프로필을 다시 불러온다)
        view.findViewById(R.id.btn_my_edit).setOnClickListener(v -> {
            if (cachedProfile == null) {
                Toast.makeText(requireContext(), "프로필을 불러오는 중이에요.", Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(ProfileEditActivity.intent(requireContext(), cachedProfile));
        });
        view.findViewById(R.id.btn_my_archive).setOnClickListener(v -> openArchiveTab());
        view.findViewById(R.id.btn_my_friends).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), FriendListActivity.class)));
        view.findViewById(R.id.tab_my_posts).setOnClickListener(v -> selectTab(TAB_POSTS));
        view.findViewById(R.id.tab_my_records).setOnClickListener(v -> selectTab(TAB_RECORDS));
        view.findViewById(R.id.tab_my_saved).setOnClickListener(v -> selectTab(TAB_SAVED));

        restoreCache();
        selectTab(TAB_POSTS);
    }

    @Override
    public void onResume() {
        super.onResume();
        // 기록·글을 추가하고 돌아와도 최신으로. 내 user_id 를 이미 알면 프로필을 기다리지 않고 게시물도 같이 요청한다.
        loadProfile();
        if (cachedProfile != null) loadPosts(cachedProfile.userId);
        loadRecords();
        loadSavedCafes();
    }

    /** 지난번 결과로 화면을 먼저 채운다 (이 계정 것일 때만) */
    private void restoreCache() {
        if (!java.util.Objects.equals(cacheOwner, currentOwner())) {
            cacheOwner = currentOwner();
            cachedProfile = null;
            cachedPosts = null;
            cachedPostTotal = 0;
            cachedRecords = null;
            cachedSaved = null;
            return;
        }
        if (cachedProfile != null) bindProfile(cachedProfile);
        if (cachedPosts != null) showPosts(cachedPosts, cachedPostTotal);
        if (cachedRecords != null) showRecords(cachedRecords);
        if (cachedSaved != null) showSavedCafes(cachedSaved);
    }

    @Nullable
    private String currentOwner() {
        return DessertApplication.container(requireContext()).tokenStore.getAccessToken();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    // ----- 프로필 -----

    private void loadProfile() {
        DessertApplication.container(requireContext()).repository.getProfile(new ApiCallback<ProfileDto>() {
            @Override
            public void onSuccess(ProfileDto profile) {
                if (root == null || profile == null) return;
                // 처음이거나 계정이 바뀌어 user_id 가 달라졌으면 그때 게시물을 요청한다
                boolean needPosts = cachedProfile == null || cachedProfile.userId != profile.userId;
                cachedProfile = profile;
                cacheOwner = currentOwner();
                bindProfile(profile);
                if (needPosts) loadPosts(profile.userId);
            }

            @Override
            public void onError(ApiError error) {
                if (root == null) return;
                Toast.makeText(requireContext(), error.userMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void bindProfile(ProfileDto p) {
        setText(R.id.tv_my_name, p.userName);
        setText(R.id.tv_my_level_tag, "Lv. " + p.userLevel);
        setText(R.id.tv_my_friend_code, p.userFriendCode == null || p.userFriendCode.isEmpty()
                ? "" : "#" + p.userFriendCode.replace("#", ""));
        TextView description = root.findViewById(R.id.tv_my_description);
        boolean noDescription = p.userDescription == null || p.userDescription.trim().isEmpty();
        description.setText(noDescription ? "소개를 적어 보세요" : p.userDescription);
        description.setTextColor(requireContext().getColor(noDescription ? R.color.text_secondary : R.color.text_primary));

        bindAvatar(p.profileImgUrl);

        setText(R.id.tv_my_sticker_count, String.valueOf(p.stickerCount));
        setText(R.id.tv_my_record_count, String.valueOf(p.recordCount));
        setText(R.id.tv_my_friend_count, String.valueOf(p.friendCount));

        bindLevel(p);
        bindRecentStickers(p.recentStickers);
    }

    /** 프로필 사진 (없으면 기본 아이콘) */
    private void bindAvatar(@Nullable String url) {
        ImageView avatar = root.findViewById(R.id.iv_my_avatar);
        View fallback = root.findViewById(R.id.iv_my_avatar_default);
        boolean has = url != null && !url.isEmpty();
        avatar.setVisibility(has ? View.VISIBLE : View.GONE);
        fallback.setVisibility(has ? View.GONE : View.VISIBLE);
        if (has) Glide.with(this).load(url).centerCrop().into(avatar);
    }

    /** 칭호 + 진행 막대: "Lv. 6까지 6개 남았어요", "24 / 30" */
    private void bindLevel(ProfileDto p) {
        setText(R.id.tv_my_title, p.userTitle == null || p.userTitle.isEmpty() ? "디저트 탐험가" : p.userTitle);
        int goal = p.stickerCount + Math.max(0, p.stickersUntilNextLevel);
        ProgressBar bar = root.findViewById(R.id.progress_my_level);
        if (p.stickersUntilNextLevel <= 0) {
            bar.setProgress(100);
            setText(R.id.tv_my_next_level, "최고 레벨에 도달했어요");
            setText(R.id.tv_my_level_progress, String.valueOf(p.stickerCount));
            return;
        }
        bar.setProgress(goal == 0 ? 0 : Math.round(p.stickerCount * 100f / goal));
        setText(R.id.tv_my_next_level, String.format(Locale.KOREA, "Lv. %d까지 %d개 남았어요",
                p.userLevel + 1, p.stickersUntilNextLevel));
        setText(R.id.tv_my_level_progress, String.format(Locale.KOREA, "%d / %d", p.stickerCount, goal));
    }

    /** 최근 모은 스티커 3칸. 3개보다 적으면 빈 칸으로 자리만 맞춘다. */
    private void bindRecentStickers(@Nullable List<ProfileDto.RecentSticker> stickers) {
        LinearLayout row = root.findViewById(R.id.my_recent_stickers);
        TextView empty = root.findViewById(R.id.tv_my_recent_empty);
        row.removeAllViews();
        if (stickers == null || stickers.isEmpty()) {
            row.setVisibility(View.GONE);
            empty.setVisibility(View.VISIBLE);
            return;
        }
        row.setVisibility(View.VISIBLE);
        empty.setVisibility(View.GONE);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int gap = dp(10);
        for (int i = 0; i < RECENT_STICKER_SLOTS; i++) {
            View cell = inflater.inflate(R.layout.item_profile_sticker, row, false);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) cell.getLayoutParams();
            if (i > 0) lp.setMarginStart(gap);
            if (i < stickers.size()) {
                ProfileDto.RecentSticker s = stickers.get(i);
                ImageView image = cell.findViewById(R.id.iv_profile_sticker);
                Glide.with(image).load(s.stickerImageUrl).into(image);
                ((TextView) cell.findViewById(R.id.tv_profile_sticker_name)).setText(s.dessertName);
                cell.setOnClickListener(v -> openArchiveTab());
            } else {
                cell.setVisibility(View.INVISIBLE);
            }
            row.addView(cell, lp);
        }
    }

    // ----- 나의 기록 / 저장한 카페 -----

    private void loadRecords() {
        records.load(new MyRecordRepository.Listener() {
            @Override
            public void onLoaded(@NonNull List<MyRecordRepository.Record> list) {
                cachedRecords = new ArrayList<>(list);
                if (root == null) return;
                showRecords(list);
            }

            @Override
            public void onFailed(@NonNull String message) {
                if (root == null) return;
                if (selectedTab == TAB_RECORDS) bindTab();
            }
        });
    }

    private void showRecords(@NonNull List<MyRecordRepository.Record> list) {
        myRecords.clear();
        myRecords.addAll(list);
        setText(R.id.tab_my_records, myRecords.isEmpty() ? "나의 기록"
                : String.format(Locale.KOREA, "나의 기록 %d", myRecords.size()));
        if (selectedTab == TAB_RECORDS) bindTab();
    }

    // ----- 저장한 카페 (담당: 배시온) -----

    private void loadSavedCafes() {
        cafeLinks.savedCafes(new com.example.dessertrip.data.GoogleCafeLinkRepository.Result<
                List<com.example.dessertrip.data.GoogleCafeLinkRepository.SavedCafe>>() {
            @Override
            public void onSuccess(@NonNull List<com.example.dessertrip.data.GoogleCafeLinkRepository.SavedCafe> list) {
                cachedSaved = new ArrayList<>(list);
                cacheOwner = currentOwner();
                if (root == null) return;
                showSavedCafes(list);
            }

            @Override
            public void onFailed(@NonNull String message) {
                if (root == null) return;
                if (savedLoaded) return;   // 이미 보여 준 목록이 있으면 그대로
                savedError = message;
                if (selectedTab == TAB_SAVED) bindTab();
            }
        });
    }

    private void showSavedCafes(@NonNull List<com.example.dessertrip.data.GoogleCafeLinkRepository.SavedCafe> list) {
        savedLoaded = true;
        savedError = null;
        savedCafes.clear();
        savedCafes.addAll(list);
        setText(R.id.tab_my_saved, savedCafes.isEmpty() ? "저장한 카페"
                : String.format(Locale.KOREA, "저장한 카페 %d", savedCafes.size()));
        if (selectedTab == TAB_SAVED) bindTab();
    }

    /** 저장한 카페: 이름 + 주소 + 저장한 날. 누르면 탐색 지도에서 그 카페 상세, ⋮ 로 저장 해제 */
    private void bindSavedCafes(LinearLayout list, TextView empty) {
        if (!savedLoaded) {
            empty.setText(savedError != null ? savedError : "저장한 카페를 불러오는 중이에요");
            empty.setVisibility(View.VISIBLE);
            return;
        }
        if (savedCafes.isEmpty()) {
            empty.setText("아직 저장한 카페가 없어요\n지도에서 마음에 드는 카페를 저장해 보세요");
            empty.setVisibility(View.VISIBLE);
            return;
        }
        empty.setVisibility(View.GONE);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (com.example.dessertrip.data.GoogleCafeLinkRepository.SavedCafe c : savedCafes) {
            View row = inflater.inflate(R.layout.item_profile_record, list, false);
            ImageView photo = row.findViewById(R.id.iv_profile_item_photo);
            photo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            photo.setImageResource(R.drawable.ic_bookmark_check);
            ((TextView) row.findViewById(R.id.tv_profile_item_title)).setText(c.cafeName);
            ((TextView) row.findViewById(R.id.tv_profile_item_sub)).setText(c.address == null ? "" : c.address);
            TextView extra = row.findViewById(R.id.tv_profile_item_extra);
            if (c.savedAt != null) extra.setText("저장 " + c.savedAt.replace('-', '.'));
            else extra.setVisibility(View.GONE);
            row.setOnClickListener(v -> openSavedCafe(c));
            row.findViewById(R.id.btn_profile_item_manage).setOnClickListener(v -> confirmUnsave(c));
            list.addView(row);
        }
    }

    /** 탐색 탭으로 가서 지도를 그 카페로 옮기고 카페 상세를 연다 (위치를 모르면 구글 지도 앱으로) */
    private void openSavedCafe(com.example.dessertrip.data.GoogleCafeLinkRepository.SavedCafe c) {
        BottomNavigationView nav = requireActivity().findViewById(R.id.bottom_nav);
        if (nav == null || c.latitude == null || c.longitude == null) {
            openSavedCafeInMaps(c);
            return;
        }
        com.example.dessertrip.ui.explore.ExploreFragment.requestOpenCafe(c.googlePlaceId,
                c.cafeName == null ? "" : c.cafeName, c.address, c.latitude, c.longitude);
        nav.setSelectedItemId(R.id.nav_explore);
    }

    /** 구글 지도 앱(없으면 브라우저)으로 그 카페 열기 */
    private void openSavedCafeInMaps(com.example.dessertrip.data.GoogleCafeLinkRepository.SavedCafe c) {
        android.net.Uri.Builder uri = android.net.Uri.parse("https://www.google.com/maps/search/").buildUpon()
                .appendQueryParameter("api", "1")
                .appendQueryParameter("query", c.cafeName == null ? "" : c.cafeName);
        if (c.googlePlaceId != null) uri.appendQueryParameter("query_place_id", c.googlePlaceId);
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri.build()));
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(requireContext(), "지도를 열 수 있는 앱이 없어요.", Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmUnsave(com.example.dessertrip.data.GoogleCafeLinkRepository.SavedCafe c) {
        new AlertDialog.Builder(requireContext())
                .setMessage("‘" + c.cafeName + "’ 저장을 해제할까요?")
                .setNegativeButton("취소", null)
                .setPositiveButton("해제", (d, w) -> {
                    if (c.googlePlaceId == null) return;
                    cafeLinks.removeBookmark(c.googlePlaceId, new com.example.dessertrip.data.GoogleCafeLinkRepository.Result<
                            com.example.dessertrip.data.GoogleCafeLinkRepository.BookmarkResult>() {
                        @Override
                        public void onSuccess(@NonNull com.example.dessertrip.data.GoogleCafeLinkRepository.BookmarkResult r) {
                            com.example.dessertrip.data.CafeDessertRepository.invalidate(c.googlePlaceId);
                            if (root == null) return;
                            loadSavedCafes();
                        }

                        @Override
                        public void onFailed(@NonNull String message) {
                            if (root == null) return;
                            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private void loadPosts(long myUserId) {
        posts.load(myUserId, new MyPostRepository.Listener() {
            @Override
            public void onLoaded(@NonNull List<MyPostRepository.Post> list, long total) {
                cachedPosts = new ArrayList<>(list);
                cachedPostTotal = total;
                if (root == null) return;
                showPosts(list, total);
            }

            @Override
            public void onFailed(@NonNull String message) {
                if (root == null) return;
                postsLoaded = true;
                if (!myPosts.isEmpty()) {   // 이미 보이는 목록은 두고 알리기만
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    return;
                }
                postsError = message;
                if (selectedTab == TAB_POSTS) bindTab();
            }
        });
    }

    private void showPosts(@NonNull List<MyPostRepository.Post> list, long total) {
        postsLoaded = true;
        postsError = null;
        myPosts.clear();
        myPosts.addAll(list);
        setText(R.id.tab_my_posts, total == 0 ? "내 게시물"
                : String.format(Locale.KOREA, "내 게시물 %d", total));
        if (selectedTab == TAB_POSTS) bindTab();
    }

    private void selectTab(int tab) {
        selectedTab = tab;
        styleTab(root.findViewById(R.id.tab_my_posts), tab == TAB_POSTS);
        styleTab(root.findViewById(R.id.tab_my_records), tab == TAB_RECORDS);
        styleTab(root.findViewById(R.id.tab_my_saved), tab == TAB_SAVED);
        bindTab();
    }

    private void styleTab(TextView tab, boolean selected) {
        tab.setTextColor(requireContext().getColor(selected ? R.color.primary : R.color.text_secondary));
        tab.setTypeface(null, selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
    }

    private void bindTab() {
        LinearLayout list = root.findViewById(R.id.my_tab_list);
        TextView empty = root.findViewById(R.id.tv_my_tab_empty);
        list.removeAllViews();

        if (selectedTab == TAB_POSTS) {
            bindPosts(list, empty);
            return;
        }
        if (selectedTab == TAB_SAVED) {
            bindSavedCafes(list, empty);
            return;
        }
        if (myRecords.isEmpty()) {
            empty.setText("아직 남긴 기록이 없어요\n도감에서 스티커를 눌러 첫 기록을 남겨 보세요");
            empty.setVisibility(View.VISIBLE);
            return;
        }
        empty.setVisibility(View.GONE);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (MyRecordRepository.Record r : myRecords) {
            View row = inflater.inflate(R.layout.item_profile_record, list, false);
            ImageView photo = row.findViewById(R.id.iv_profile_item_photo);
            // 목록 응답에는 기록 사진이 없어서 스티커 이미지를 보여 준다
            photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            photo.setPadding(dp(6), dp(6), dp(6), dp(6));
            Glide.with(photo).load(r.stickerUrl).into(photo);
            ((TextView) row.findViewById(R.id.tv_profile_item_title)).setText(r.name);
            ((TextView) row.findViewById(R.id.tv_profile_item_sub)).setText(r.subtitle());
            // 좋아요·댓글 수는 커뮤니티 공유 정보가 목록 응답에 생기면 표시
            row.findViewById(R.id.tv_profile_item_extra).setVisibility(View.GONE);
            View.OnClickListener open = v -> openRecord(r);
            row.setOnClickListener(open);
            row.findViewById(R.id.btn_profile_item_manage).setOnClickListener(open);
            list.addView(row);
        }
    }

    /** 내 게시물: 썸네일 + 제목 + 날짜 + "♡ 24   댓글 3" + 수정·삭제 */
    private void bindPosts(LinearLayout list, TextView empty) {
        if (!postsLoaded) {
            empty.setText("내 게시물을 불러오는 중이에요");
            empty.setVisibility(View.VISIBLE);
            return;
        }
        if (myPosts.isEmpty()) {
            empty.setText(postsError != null ? postsError
                    : "아직 작성한 게시물이 없어요\n커뮤니티에 첫 글을 남겨 보세요");
            empty.setVisibility(View.VISIBLE);
            return;
        }
        empty.setVisibility(View.GONE);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (MyPostRepository.Post post : myPosts) {
            View row = inflater.inflate(R.layout.item_profile_record, list, false);
            ImageView photo = row.findViewById(R.id.iv_profile_item_photo);
            if (post.thumbnailUrl != null && !post.thumbnailUrl.isEmpty()) {
                Glide.with(photo).load(post.thumbnailUrl).centerCrop().into(photo);
            }
            ((TextView) row.findViewById(R.id.tv_profile_item_title)).setText(post.title);
            String date = MyRecordRepository.Record.dateText(post.createdAt);
            ((TextView) row.findViewById(R.id.tv_profile_item_sub)).setText(date == null ? "" : date);
            ((TextView) row.findViewById(R.id.tv_profile_item_extra)).setText(String.format(Locale.KOREA,
                    "♡ %d   댓글 %d", post.likeCount, post.commentCount));
            row.setOnClickListener(v -> openPost(post.postId));
            View manage = row.findViewById(R.id.btn_profile_item_manage);
            manage.setOnClickListener(v -> showPostMenu(manage, post));
            list.addView(row);
        }
    }

    /** 수정·삭제 메뉴 */
    private void showPostMenu(View anchor, MyPostRepository.Post post) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(0, 1, 0, "수정");
        menu.getMenu().add(0, 2, 1, "삭제");
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                Intent intent = new Intent(requireContext(), PostWriteActivity.class);
                intent.putExtra("post_id", post.postId);
                startActivity(intent);
            } else {
                confirmDeletePost(post);
            }
            return true;
        });
        menu.show();
    }

    private void confirmDeletePost(MyPostRepository.Post post) {
        new AlertDialog.Builder(requireContext())
                .setTitle("게시물 삭제")
                .setMessage("이 게시물을 삭제하시겠습니까?")
                .setPositiveButton("삭제", (d, w) -> posts.delete(post.postId, success -> {
                    if (root == null) return;
                    if (success) {
                        Toast.makeText(requireContext(), "게시물을 삭제했어요.", Toast.LENGTH_SHORT).show();
                        loadProfile();
                        if (cachedProfile != null) loadPosts(cachedProfile.userId); // 개수와 목록 다시 불러오기
                    } else {
                        Toast.makeText(requireContext(), "삭제하지 못했어요. 잠시 후 다시 시도해 주세요.",
                                Toast.LENGTH_SHORT).show();
                    }
                }))
                .setNegativeButton("취소", null)
                .show();
    }

    // ----- 이동 -----

    private void openPost(int postId) {
        Intent intent = new Intent(requireContext(), PostDetailActivity.class);
        intent.putExtra("post_id", postId);
        startActivity(intent);
    }

    /** 기록 화면(테이스팅 노트)에서 보기·수정·삭제 */
    private void openRecord(MyRecordRepository.Record r) {
        Intent intent = new Intent(requireContext(), RecordActivity.class);
        intent.putExtra(RecordActivity.EXTRA_STICKER_ID, r.dessertId);
        startActivity(intent);
    }

    /** 하단 탭을 "내 도감"으로 바꾼다 */
    private void openArchiveTab() {
        BottomNavigationView nav = requireActivity().findViewById(R.id.bottom_nav);
        if (nav != null) nav.setSelectedItemId(R.id.nav_archive);
    }

    /**
     * 알림 화면. 알림 화면은 feature/cafe-detail 브랜치에 있어서,
     * develop에 합쳐지기 전에는 클래스 이름으로 열고 없으면 안내만 한다.
     */
    private void openNotifications() {
        try {
            startActivity(new Intent().setClassName(requireContext(), NOTIFICATION_ACTIVITY));
        } catch (ActivityNotFoundException e) {
            comingSoon("알림");
        }
    }

    private void comingSoon(String what) {
        Toast.makeText(requireContext(), what + " 화면은 준비 중이에요.", Toast.LENGTH_SHORT).show();
    }

    private void setText(int id, @Nullable String text) {
        ((TextView) root.findViewById(id)).setText(text == null ? "" : text);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
