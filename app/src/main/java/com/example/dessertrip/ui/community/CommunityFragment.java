package com.example.dessertrip.ui.community;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.dessertrip.R;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;

import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.example.dessertrip.ui.friend.FriendPlateActivity;
import com.example.dessertrip.ui.friend.data.FriendListDto;
import com.example.dessertrip.ui.trending.data.TrendingDessertDto;

import retrofit2.Call;
import java.util.List;

public class CommunityFragment extends Fragment {

    private View[] previewItems;

    private TextView[] trendingRankViews;
    private TextView trendingUpdatedAt;
    private TextView trendingStatus;
    private View trendingItems;

    private Call<TrendingDessertDto> trendingCall;
    private int trendingLoadVersion = 0;

    private LinearLayout layoutFriendList;
    private TextView friendStatus;
    private View friendScroll;

    private Call<FriendListDto> friendListCall;
    private int friendLoadVersion = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_community, container, false);
        // 상태바와 커뮤니티 제목이 겹치지 않도록 처리
        int baseTop = view.getPaddingTop();

        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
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

        ViewCompat.requestApplyInsets(view);
        trendingUpdatedAt =
                view.findViewById(R.id.tv_trending_updated_at);

        trendingStatus =
                view.findViewById(R.id.tv_trending_status);

        trendingItems =
                view.findViewById(R.id.layout_trending_items);

        trendingRankViews = new TextView[]{
                view.findViewById(R.id.tv_trending_rank_1),
                view.findViewById(R.id.tv_trending_rank_2),
                view.findViewById(R.id.tv_trending_rank_3)
        };

        view.findViewById(R.id.tv_more_posts).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PostListActivity.class)));

        // 친구 목록 영역 초기화
        layoutFriendList = view.findViewById(R.id.layout_friend_list);
        friendStatus = view.findViewById(R.id.tv_community_friend_status);
        friendScroll = view.findViewById(R.id.scroll_community_friends);

        previewItems = new View[]{
                view.findViewById(R.id.post_item_1),
                view.findViewById(R.id.post_item_2),
                view.findViewById(R.id.post_item_3)
        };
        for (View item : previewItems) {
            item.setVisibility(View.GONE);
        }

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();

        if (getContext() == null) return;

        loadRecentPosts();
        loadFriends();
        loadTrendingDesserts();
    }

    private void loadTrendingDesserts() {
        if (trendingRankViews == null) return;

        final int version = ++trendingLoadVersion;

        if (trendingCall != null) {
            trendingCall.cancel();
        }

        trendingItems.setVisibility(View.GONE);
        trendingUpdatedAt.setVisibility(View.GONE);
        trendingStatus.setVisibility(View.VISIBLE);
        trendingStatus.setText("인기 디저트 불러오는 중...");

        trendingCall = DessertApplication.container(requireContext())
                .trendingDessertRepository.getTrendingDesserts(
                        new ApiCallback<TrendingDessertDto>() {

                            @Override
                            public void onSuccess(TrendingDessertDto data) {
                                if (!isAdded()
                                        || trendingRankViews == null
                                        || version != trendingLoadVersion) return;

                                for (TextView rankView : trendingRankViews) {
                                    rankView.setVisibility(View.GONE);
                                }

                                if (data != null && data.updatedAt != null) {
                                    String time = data.updatedAt.replace("T", " ");

                                    if (time.length() >= 16) {
                                        time = time.substring(0, 16);
                                    }

                                    trendingUpdatedAt.setText(time + " 기준");
                                    trendingUpdatedAt.setVisibility(View.VISIBLE);
                                }

                                if (data == null
                                        || data.items == null
                                        || data.items.isEmpty()) {

                                    trendingStatus.setText("아직 집계된 인기 디저트가 없어요.");
                                    trendingStatus.setVisibility(View.VISIBLE);
                                    return;
                                }

                                trendingStatus.setVisibility(View.GONE);
                                trendingItems.setVisibility(View.VISIBLE);

                                int count = Math.min(data.items.size(), 3);

                                for (int i = 0; i < count; i++) {
                                    TrendingDessertDto.Item item = data.items.get(i);

                                    trendingRankViews[i].setText(
                                            item.rank + " " + item.categoryName
                                    );

                                    trendingRankViews[i].setVisibility(View.VISIBLE);
                                }
                            }

                            @Override
                            public void onError(ApiError error) {
                                if (!isAdded()
                                        || trendingRankViews == null
                                        || version != trendingLoadVersion) return;

                                trendingItems.setVisibility(View.GONE);
                                trendingUpdatedAt.setVisibility(View.GONE);
                                trendingStatus.setVisibility(View.VISIBLE);
                                trendingStatus.setText("인기 디저트를 불러오지 못했어요.");
                            }
                        });
    }

    private void loadRecentPosts() {
        DessertApplication.container(requireContext()).postRepository.getAll("latest", new ApiCallback<List<Post>>() {
            @Override
            public void onSuccess(List<Post> posts) {
                if (!isAdded() || previewItems == null) return;

                for (int i = 0; i < previewItems.length; i++) {
                    View itemView = previewItems[i];
                    if (posts != null && i < posts.size()) {
                        Post p = posts.get(i);
                        itemView.setVisibility(View.VISIBLE);
                        ((TextView) itemView.findViewById(R.id.tv_post_title)).setText(p.getPost_title());
                        ((TextView) itemView.findViewById(R.id.tv_post_preview)).setText(p.getPost_content());
                        ((TextView) itemView.findViewById(R.id.tv_post_meta)).setText(
                                "댓글 " + p.getComment_count() + "  ♡ " + p.getLike_count() + "  " + p.getCreated_at()
                        );
                        itemView.setOnClickListener(v -> {
                            Intent intent = new Intent(requireContext(), PostDetailActivity.class);
                            intent.putExtra("post_id", p.getPost_id());
                            intent.putExtra("post_category_id", p.getPost_category_id());
                            startActivity(intent);
                        });
                    } else {
                        itemView.setVisibility(View.GONE);
                    }
                }
            }

            @Override
            public void onError(ApiError error) {
            }
        });
    }

    // 친구 목록 조회
    private void loadFriends() {

        if (!isAdded() || layoutFriendList == null) return;

        final int version = ++friendLoadVersion;

        if (friendListCall != null) {
            friendListCall.cancel();
        }

        layoutFriendList.removeAllViews();
        showFriendStatus("친구 목록을 불러오는 중...");

        friendListCall = DessertApplication.container(requireContext())
                .friendRepository.getFriends(
                        null,
                        new ApiCallback<FriendListDto>() {

                            @Override
                            public void onSuccess(FriendListDto data) {

                                if (!isAdded()
                                        || layoutFriendList == null
                                        || version != friendLoadVersion) {
                                    return;
                                }

                                if (data == null || data.friends == null) {
                                    showFriendStatus("친구 목록을 불러오지 못했어요.");
                                    return;
                                }

                                renderFriends(data.friends);
                            }

                            @Override
                            public void onError(ApiError error) {

                                if (!isAdded()
                                        || layoutFriendList == null
                                        || version != friendLoadVersion) {
                                    return;
                                }

                                showFriendStatus("친구 목록 조회에 실패했어요.");
                            }
                        }
                );
    }

    // 친구 카드 표시
    private void renderFriends(List<FriendListDto.FriendItem> friends) {

        layoutFriendList.removeAllViews();

        if (friends.isEmpty()) {
            showFriendStatus("아직 등록된 친구가 없어요.");
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (FriendListDto.FriendItem friend : friends) {

            if (friend == null || friend.userId <= 0) {
                continue;
            }

            View item = inflater.inflate(
                    R.layout.item_community_friend,
                    layoutFriendList,
                    false
            );

            ImageView avatar =
                    item.findViewById(R.id.iv_community_friend_avatar);

            TextView name =
                    item.findViewById(R.id.tv_community_friend_name);

            name.setText(
                    friend.nickname == null
                            ? "친구"
                            : friend.nickname
            );

            Glide.with(this)
                    .load(friend.profileImageUrl)
                    .placeholder(R.drawable.profile_sample)
                    .fallback(R.drawable.profile_sample)
                    .error(R.drawable.profile_sample)
                    .circleCrop()
                    .into(avatar);

            item.setOnClickListener(v -> {

                Intent intent = new Intent(
                        requireContext(),
                        FriendPlateActivity.class
                );

                intent.putExtra(
                        FriendPlateActivity.EXTRA_USER_ID,
                        friend.userId
                );

                startActivity(intent);
            });

            layoutFriendList.addView(item);
        }

        if (layoutFriendList.getChildCount() == 0) {
            showFriendStatus("표시할 수 있는 친구가 없어요.");
            return;
        }

        friendStatus.setVisibility(View.GONE);
        friendScroll.setVisibility(View.VISIBLE);
    }

    // 친구 목록 상태 안내
    private void showFriendStatus(String message) {

        friendStatus.setText(message);
        friendStatus.setVisibility(View.VISIBLE);
        friendScroll.setVisibility(View.GONE);
    }

    @Override
    public void onDestroyView() {

        friendLoadVersion++;

        if (friendListCall != null) {
            friendListCall.cancel();
            friendListCall = null;
        }

        layoutFriendList = null;
        friendStatus = null;
        friendScroll = null;

        trendingLoadVersion++;

        if (trendingCall != null) {
            trendingCall.cancel();
            trendingCall = null;
        }

        trendingRankViews = null;
        trendingUpdatedAt = null;
        trendingStatus = null;
        trendingItems = null;

        super.onDestroyView();
    }

}