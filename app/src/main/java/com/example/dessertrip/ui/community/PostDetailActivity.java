package com.example.dessertrip.ui.community;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.example.dessertrip.BuildConfig;
import com.example.dessertrip.R;
import com.example.dessertrip.ui.cafe.CafeDetailSheet;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PostDetailActivity extends AppCompatActivity {

    public static final int CATEGORY_FREE = 1;
    public static final int CATEGORY_NOTE = 3;

    private Integer currentUserId = null;
    private String currentUserName = null;
    private int postAuthorId = -1;
    private String postAuthorName = null;

    private int postId;
    private int categoryId;
    private boolean isLiked = false;
    private boolean isBookmarked = false;
    private Integer replyTargetCommentId = null;
    private Integer editTargetCommentId = null;

    private ImageView ivLike;
    private TextView tvLikeCount;
    private TextView tvCommentCount;
    private ImageView tvBookmarkBtn;
    private EditText etComment;
    private TextView btnSubmitComment;
    private LinearLayout layoutComments;
    private CafeDetailSheet cafeDetailSheet;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        View btnMenu = findViewById(R.id.tv_menu);
        if (btnMenu != null) {
            btnMenu.setVisibility(View.GONE);
            btnMenu.setOnClickListener(v -> showMenu(v));
        }
        loadMyProfile();
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        postId = getIntent().getIntExtra("post_id", -1);
        categoryId = getIntent().getIntExtra("post_category_id", CATEGORY_FREE);

        if (categoryId == CATEGORY_NOTE) {
            setContentView(R.layout.activity_post_tasting_note_detail);
        } else {
            setContentView(R.layout.activity_post_detail);
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime()
            );
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        ivLike = findViewById(R.id.iv_like);
        tvLikeCount = findViewById(R.id.tv_like_count);
        tvCommentCount = findViewById(R.id.tv_comment_count);
        tvBookmarkBtn = findViewById(R.id.tv_bookmark);
        etComment = findViewById(R.id.et_comment);
        btnSubmitComment = findViewById(R.id.tv_comment_submit);
        layoutComments = findViewById(R.id.layout_comments);

        findViewById(R.id.tv_back).setOnClickListener(v -> finish());
        findViewById(R.id.tv_menu).setOnClickListener(v -> showMenu(v));

        if (tvBookmarkBtn != null) {
            tvBookmarkBtn.setOnClickListener(v -> onToggleBookmark());
        }

        if (ivLike != null) {
            ivLike.setOnClickListener(v -> onTogglePostLike());
        }

        if (btnSubmitComment != null) {
            btnSubmitComment.setOnClickListener(v -> submitComment());
        }
        View sheetView = findViewById(R.id.cafe_detail_sheet);
        if (sheetView != null) {
            cafeDetailSheet = new CafeDetailSheet(this, sheetView);
        }
        initViews();
        loadMyProfile();
    }
    private void initViews() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime()
            );
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        View btnMenu = findViewById(R.id.tv_menu);
        if (btnMenu != null) {
            btnMenu.setOnClickListener(v -> showMenu(v));
            updatePostMenuVisibility();
        }

        ivLike = findViewById(R.id.iv_like);
        tvLikeCount = findViewById(R.id.tv_like_count);
        tvCommentCount = findViewById(R.id.tv_comment_count);
        tvBookmarkBtn = findViewById(R.id.tv_bookmark);
        etComment = findViewById(R.id.et_comment);
        btnSubmitComment = findViewById(R.id.tv_comment_submit);
        layoutComments = findViewById(R.id.layout_comments);

        View btnBack = findViewById(R.id.tv_back);
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());

        if (tvBookmarkBtn != null) {
            tvBookmarkBtn.setOnClickListener(v -> onToggleBookmark());
        }
        if (ivLike != null) {
            ivLike.setOnClickListener(v -> onTogglePostLike());
        }
        if (btnSubmitComment != null) {
            btnSubmitComment.setOnClickListener(v -> submitComment());
        }

        View sheetView = findViewById(R.id.cafe_detail_sheet);
        if (sheetView != null) {
            cafeDetailSheet = new CafeDetailSheet(this, sheetView);
        }
    }
    private void loadMyProfile() {
        DessertApplication.container(this).postRepository.getMyProfile(
                new ApiCallback<CommunityApi.MyProfileDto>() {
                    @Override
                    public void onSuccess(CommunityApi.MyProfileDto me) {
                        if (me != null) {
                            currentUserId = me.userId;
                            currentUserName = me.userName;
                            updatePostMenuVisibility();
                            loadComments(); // 내 정보 로드 완료 후 댓글 버튼 다시 갱신
                        }
                    }

                    @Override
                    public void onError(ApiError error) {
                        // 비로그인 등 실패 시 메뉴 숨김 유지
                    }
                });
    }

    private boolean isMine(int targetUserId, String targetUserName) {
        if (currentUserId != null && targetUserId > 0) {
            return currentUserId == targetUserId;
        }
        return currentUserName != null && currentUserName.equals(targetUserName);
    }

    private void updatePostMenuVisibility() {
        View btnMenu = findViewById(R.id.tv_menu);
        if (btnMenu == null) return;
        btnMenu.setVisibility(isMine(postAuthorId, postAuthorName) ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (postId == -1) return;
        loadPostDetail();
        loadComments();
    }

    private void showKeyboard(View view) {
        if (view == null) return;
        view.post(() -> {
            view.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
            }
            View scroll = findViewById(R.id.scroll_post_detail);
            if (scroll instanceof android.widget.ScrollView) {
                android.widget.ScrollView sv = (android.widget.ScrollView) scroll;
                sv.postDelayed(() -> {
                    View child = sv.getChildAt(0);
                    if (child != null) {
                        sv.smoothScrollTo(0, child.getBottom());
                    }
                    view.requestFocus();
                }, 150);
            }
        });
    }

    private void loadPostDetail() {
        DessertApplication.container(this).postRepository.getDetail(postId, new ApiCallback<Post>() {
            @Override
            public void onSuccess(Post post) {
                if (post == null) {
                    finish();
                    return;
                }
                postAuthorId = post.getAuthor_id();
                postAuthorName = post.getAuthor_name();
                updatePostMenuVisibility();

                categoryId = post.getPost_category_id();
                int serverCategoryId = post.getPost_category_id();
                if (serverCategoryId != categoryId) {
                    categoryId = serverCategoryId;
                    setContentView(categoryId == CATEGORY_NOTE
                            ? R.layout.activity_post_tasting_note_detail
                            : R.layout.activity_post_detail);
                    initViews(); // onCreate에서 findViewById 하던 뷰 초기화 코드를 메서드로 분리해 호출
                }
                setTextIfExists(R.id.tv_post_title, post.getPost_title());
                setTextIfExists(R.id.tv_post_content, post.getPost_content());

                // 디저트 이름이 있으면 디저트 이름을 보여주고, 없으면 게시글 제목 표시
                String displayDessertName = (post.getDessert_name() != null && !post.getDessert_name().isBlank())
                        ? post.getDessert_name()
                        : post.getPost_title();
                setTextIfExists(R.id.tv_dessert_name, displayDessertName);
                setTextIfExists(R.id.tv_tasting_review, post.getPost_content());

                // 카페 이름(있을 때만) · 카테고리 표시
                TextView tvTastingMeta = findViewById(R.id.tv_tasting_meta);
                if (tvTastingMeta != null) {
                    List<String> metaParts = new ArrayList<>();
                    if (post.getCafe_name() != null && !post.getCafe_name().isBlank()) {
                        metaParts.add(post.getCafe_name());
                    }
                    if (post.getDessert_category_name() != null && !post.getDessert_category_name().isBlank()) {
                        metaParts.add(post.getDessert_category_name());
                    }
                    if (post.getVisit_date() != null && !post.getVisit_date().isBlank()) {
                        metaParts.add(post.getVisit_date() + " 방문");
                    }
                    if (!metaParts.isEmpty()) {
                        tvTastingMeta.setText(String.join(" · ", metaParts));
                        tvTastingMeta.setVisibility(View.VISIBLE);
                    } else {
                        tvTastingMeta.setVisibility(View.GONE);
                    }
                }
                TextView btnStore = findViewById(R.id.tv_store_info);
                if (btnStore != null) {
                    if (post.getCafe_name() != null && !post.getCafe_name().isBlank() && cafeDetailSheet != null) {
                        btnStore.setText(post.getCafe_name() + " 정보 보기  →");
                        btnStore.setVisibility(View.VISIBLE);
                        btnStore.setOnClickListener(v -> {
                            double lat = post.getCafe_latitude() != null ? post.getCafe_latitude() : 0.0;
                            double lng = post.getCafe_longitude() != null ? post.getCafe_longitude() : 0.0;
                            cafeDetailSheet.showServerCafe(post.getCafe_name(), post.getCafe_address(), lat, lng);
                        });
                    } else {
                        btnStore.setVisibility(View.GONE);
                    }
                }

                setTextIfExists(R.id.tv_author_nickname, post.getAuthor_name());
                setTextIfExists(R.id.tv_post_date, post.getCreated_at());
                setTextIfExists(R.id.tv_like_count, String.valueOf(post.getLike_count()));
                setTextIfExists(R.id.tv_comment_count, String.valueOf(post.getComment_count()));

                isLiked = post.isIs_liked();
                isBookmarked = post.isIs_bookmarked();
                updateLikeUi();
                updateBookmarkUi();

                if (post.getRating() != null) {
                    double r = post.getRating();
                    setTextIfExists(R.id.tv_rating_number, String.valueOf(r));
                    int fullStars = (int) Math.round(r);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < 5; i++) {
                        sb.append(i < fullStars ? "★" : "☆");
                    }
                    setTextIfExists(R.id.tv_dessert_rating, sb.toString());
                }

                ImageView ivPostImage = findViewById(R.id.iv_post_image);
                if (ivPostImage != null) {
                    List<String> images = post.getImages();
                    if (images != null && !images.isEmpty() && images.get(0) != null && !images.get(0).isEmpty()) {
                        String url = resolveImageUrl(images.get(0));
                        ivPostImage.setVisibility(View.VISIBLE);
                        Glide.with(PostDetailActivity.this)
                                .load(url)
                                .into(ivPostImage);
                    } else {
                        ivPostImage.setVisibility(View.GONE);
                    }
                }
            }

            @Override
            public void onError(ApiError error) {
                Toast.makeText(PostDetailActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private String resolveImageUrl(String raw) {
        if (raw.startsWith("http://") || raw.startsWith("https://")) {
            return raw;
        }
        String base = BuildConfig.BASE_URL;
        if (base.endsWith("/") && raw.startsWith("/")) {
            return base + raw.substring(1);
        }
        return base + raw;
    }

    private void updateLikeUi() {
        if (ivLike == null) return;
        if (isLiked) {
            ivLike.setColorFilter(Color.parseColor("#E85D75"));
        } else {
            ivLike.setColorFilter(ContextCompat.getColor(this, R.color.text_secondary));
        }
    }

    private void updateBookmarkUi() {
        if (tvBookmarkBtn == null) return;
        if (isBookmarked) {
            tvBookmarkBtn.setImageResource(R.drawable.ic_bookmark_check);   // 채워진 이미지
        } else {
            tvBookmarkBtn.setImageResource(R.drawable.ic_bookmark);  // 빈 이미지
        }
    }

    private void onTogglePostLike() {
        if (postId == -1) return;
        DessertApplication.container(this).postRepository.toggleLike(postId, isLiked,
                new ApiCallback<CommunityApi.LikeResponse>() {
                    @Override
                    public void onSuccess(CommunityApi.LikeResponse res) {
                        if (res == null) return;
                        isLiked = res.isLiked;
                        updateLikeUi();
                        if (tvLikeCount != null) {
                            tvLikeCount.setText(String.valueOf(res.likeCount));
                        }
                    }

                    @Override
                    public void onError(ApiError error) {
                        Toast.makeText(PostDetailActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void onToggleBookmark() {
        if (postId == -1) return;
        DessertApplication.container(this).postRepository.toggleBookmark(postId, isBookmarked,
                new ApiCallback<CommunityApi.BookmarkResponse>() {
                    @Override
                    public void onSuccess(CommunityApi.BookmarkResponse res) {
                        if (res == null) return;
                        isBookmarked = res.isBookmarked;
                        updateBookmarkUi();
                        Toast.makeText(PostDetailActivity.this,
                                isBookmarked ? "게시글을 북마크했어요" : "북마크를 해제했어요",
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(ApiError error) {
                        Toast.makeText(PostDetailActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void loadComments() {
        if (postId == -1 || layoutComments == null) return;
        DessertApplication.container(this).postRepository.getComments(postId,
                new ApiCallback<List<CommunityApi.CommentItemDto>>() {
                    @Override
                    public void onSuccess(List<CommunityApi.CommentItemDto> comments) {
                        renderComments(comments);
                    }

                    @Override
                    public void onError(ApiError error) {
                    }
                });
    }

    private void renderComments(List<CommunityApi.CommentItemDto> comments) {
        if (layoutComments == null) return;
        layoutComments.removeAllViews();

        int totalCount = comments != null ? comments.size() : 0;
        if (tvCommentCount != null) {
            tvCommentCount.setText(String.valueOf(totalCount));
        }

        View topDivider = new View(this);
        LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        divParams.topMargin = dp(4);
        divParams.bottomMargin = dp(18);
        topDivider.setLayoutParams(divParams);
        topDivider.setBackgroundColor(Color.parseColor("#EAE7E1"));
        layoutComments.addView(topDivider);

        TextView sectionTitle = new TextView(this);
        sectionTitle.setText("댓글 " + totalCount);
        sectionTitle.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.bottomMargin = dp(16);
        sectionTitle.setLayoutParams(titleParams);
        layoutComments.addView(sectionTitle);

        if (comments == null || comments.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("아직 댓글이 없어요. 첫 번째 댓글을 남겨보세요!");
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            empty.setTextSize(14f);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(28), 0, dp(28));
            layoutComments.addView(empty);
            return;
        }

        List<CommunityApi.CommentItemDto> parents = new ArrayList<>();
        Map<Integer, List<CommunityApi.CommentItemDto>> childrenMap = new HashMap<>();

        for (CommunityApi.CommentItemDto c : comments) {
            if (c.parentCommentId == null) {
                parents.add(c);
            } else {
                childrenMap.computeIfAbsent(c.parentCommentId, k -> new ArrayList<>()).add(c);
            }
        }

        for (int i = 0; i < parents.size(); i++) {
            CommunityApi.CommentItemDto parent = parents.get(i);
            layoutComments.addView(createCommentRow(parent, false));

            List<CommunityApi.CommentItemDto> replies = childrenMap.get(parent.commentId);
            if (replies != null) {
                for (CommunityApi.CommentItemDto reply : replies) {
                    layoutComments.addView(createCommentRow(reply, true));
                }
            }

            if (i < parents.size() - 1) {
                View itemDivider = new View(this);
                LinearLayout.LayoutParams itemDivParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
                itemDivParams.topMargin = dp(6);
                itemDivParams.bottomMargin = dp(16);
                itemDivider.setLayoutParams(itemDivParams);
                itemDivider.setBackgroundColor(Color.parseColor("#F0EDE8"));
                layoutComments.addView(itemDivider);
            }
        }
    }

    private View createCommentRow(CommunityApi.CommentItemDto item, boolean isReply) {
        PostRepository repo = DessertApplication.container(this).postRepository;

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.bottomMargin = dp(12);

        if (isReply) {
            rowParams.setMarginStart(dp(24));
            GradientDrawable replyBg = new GradientDrawable();
            replyBg.setColor(Color.parseColor("#F8F6F2"));
            replyBg.setCornerRadius(dp(12));
            row.setBackground(replyBg);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
        } else {
            row.setPadding(dp(2), dp(4), dp(2), dp(4));
        }
        row.setLayoutParams(rowParams);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        if (isReply) {
            TextView tvArrow = new TextView(this);
            tvArrow.setText("↳ ");
            tvArrow.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            tvArrow.setTextSize(14f);
            topBar.addView(tvArrow);
        }

        ImageView ivAvatar = new ImageView(this);
        LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(dp(32), dp(32));
        avatarParams.setMarginEnd(dp(10));
        ivAvatar.setLayoutParams(avatarParams);
        ivAvatar.setImageResource(R.drawable.ic_launcher_foreground);
        topBar.addView(ivAvatar);

        LinearLayout nameDateCol = new LinearLayout(this);
        nameDateCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ndParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nameDateCol.setLayoutParams(ndParams);

        TextView tvAuthor = new TextView(this);
        tvAuthor.setText(item.userName != null ? item.userName : "익명");
        tvAuthor.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        tvAuthor.setTextSize(14f);
        tvAuthor.setTypeface(null, Typeface.BOLD);
        nameDateCol.addView(tvAuthor);

        TextView tvDate = new TextView(this);
        tvDate.setText(repo.formatDate(item.createdAt));
        tvDate.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        tvDate.setTextSize(11.5f);
        nameDateCol.addView(tvDate);

        topBar.addView(nameDateCol);

        if (isMine(item.userId, item.userName)) {
            TextView tvEdit = new TextView(this);
            tvEdit.setText("수정");
            tvEdit.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            tvEdit.setTextSize(12.5f);
            tvEdit.setPadding(dp(8), dp(4), dp(6), dp(4));
            tvEdit.setOnClickListener(v -> startEditComment(item));
            topBar.addView(tvEdit);

            TextView tvDelete = new TextView(this);
            tvDelete.setText("삭제");
            tvDelete.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            tvDelete.setTextSize(12.5f);
            tvDelete.setPadding(dp(6), dp(4), 0, dp(4));
            tvDelete.setOnClickListener(v -> confirmDeleteComment(item.commentId));
            topBar.addView(tvDelete);
        }

        row.addView(topBar);

        int contentStartMargin = isReply ? dp(54) : dp(42);

        TextView tvBody = new TextView(this);
        tvBody.setText(item.commentText != null ? item.commentText : "");
        tvBody.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        tvBody.setTextSize(14.5f);
        tvBody.setLineSpacing(0f, 1.35f);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyParams.topMargin = dp(8);
        bodyParams.setMarginStart(contentStartMargin);
        tvBody.setLayoutParams(bodyParams);
        row.addView(tvBody);

        LinearLayout actionBar = new LinearLayout(this);
        actionBar.setOrientation(LinearLayout.HORIZONTAL);
        actionBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionParams.topMargin = dp(10);
        actionParams.setMarginStart(contentStartMargin);
        actionBar.setLayoutParams(actionParams);

        TextView tvCommentLike = new TextView(this);
        tvCommentLike.setText((item.isLiked ? "♥ " : "♡ ") + item.likeCount);
        tvCommentLike.setTextColor(item.isLiked
                ? Color.parseColor("#E85D75")
                : ContextCompat.getColor(this, R.color.text_secondary));
        tvCommentLike.setTextSize(12.5f);
        tvCommentLike.setPadding(0, dp(2), dp(12), dp(2));
        tvCommentLike.setOnClickListener(v ->
                repo.toggleCommentLike(item.commentId, item.isLiked, new ApiCallback<CommunityApi.CommentLikeResponse>() {
                    @Override
                    public void onSuccess(CommunityApi.CommentLikeResponse res) {
                        loadComments();
                    }

                    @Override
                    public void onError(ApiError error) {
                        Toast.makeText(PostDetailActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
                    }
                }));
        actionBar.addView(tvCommentLike);

        if (!isReply) {
            TextView tvReply = new TextView(this);
            tvReply.setText("답글 달기");
            tvReply.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            tvReply.setTextSize(12.5f);
            tvReply.setTypeface(null, Typeface.BOLD);
            tvReply.setPadding(dp(4), dp(2), dp(8), dp(2));
            tvReply.setOnClickListener(v -> {
                editTargetCommentId = null;
                replyTargetCommentId = item.commentId;
                if (btnSubmitComment != null) btnSubmitComment.setText("등록");
                if (etComment != null) {
                    etComment.setText("");
                    etComment.setHint((item.userName != null ? item.userName : "익명") + "님에게 답글 입력 중 (취소하려면 빈 칸 전송)");
                    showKeyboard(etComment);
                }
            });
            actionBar.addView(tvReply);
        }

        row.addView(actionBar);
        return row;
    }

    private void startEditComment(CommunityApi.CommentItemDto item) {
        replyTargetCommentId = null;
        editTargetCommentId = item.commentId;
        if (btnSubmitComment != null) {
            btnSubmitComment.setText("수정");
        }
        if (etComment != null) {
            String current = item.commentText != null ? item.commentText : "";
            etComment.setHint("댓글 수정 중 (취소하려면 빈 칸 전송)");
            etComment.setText(current);
            etComment.setSelection(current.length());
            showKeyboard(etComment);
        }
    }

    private void resetCommentInput() {
        replyTargetCommentId = null;
        editTargetCommentId = null;
        if (btnSubmitComment != null) {
            btnSubmitComment.setText("등록");
        }
        if (etComment != null) {
            etComment.setText("");
            etComment.setHint("댓글을 입력하세요");
        }
    }

    private void submitComment() {
        if (postId == -1 || etComment == null) return;
        String text = etComment.getText().toString().trim();
        if (text.isEmpty()) {
            if (editTargetCommentId != null) {
                resetCommentInput();
                Toast.makeText(this, "댓글 수정을 취소했어요", Toast.LENGTH_SHORT).show();
            } else if (replyTargetCommentId != null) {
                resetCommentInput();
                Toast.makeText(this, "답글 작성을 취소했어요", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "댓글 내용을 입력해 주세요", Toast.LENGTH_SHORT).show();
            }
            return;
        }

        PostRepository repo = DessertApplication.container(this).postRepository;

        if (editTargetCommentId != null) {
            repo.updateComment(editTargetCommentId, text, new ApiCallback<CommunityApi.CommentItemDto>() {
                @Override
                public void onSuccess(CommunityApi.CommentItemDto updated) {
                    resetCommentInput();
                    Toast.makeText(PostDetailActivity.this, "댓글을 수정했어요", Toast.LENGTH_SHORT).show();
                    loadComments();
                }

                @Override
                public void onError(ApiError error) {
                    Toast.makeText(PostDetailActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
                }
            });
            return;
        }

        repo.addComment(postId, text, replyTargetCommentId,
                new ApiCallback<CommunityApi.CommentItemDto>() {
                    @Override
                    public void onSuccess(CommunityApi.CommentItemDto created) {
                        resetCommentInput();
                        loadComments();
                    }

                    @Override
                    public void onError(ApiError error) {
                        Toast.makeText(PostDetailActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void confirmDeleteComment(int commentId) {
        new AlertDialog.Builder(this)
                .setMessage("댓글을 삭제하시겠습니까?")
                .setNegativeButton("취소", null)
                .setPositiveButton("삭제", (d, w) ->
                        DessertApplication.container(this).postRepository.deleteComment(commentId,
                                new ApiCallback<Void>() {
                                    @Override
                                    public void onSuccess(Void ignored) {
                                        if (editTargetCommentId != null && editTargetCommentId == commentId) {
                                            resetCommentInput();
                                        }
                                        loadComments();
                                    }

                                    @Override
                                    public void onError(ApiError error) {
                                        Toast.makeText(PostDetailActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
                                    }
                                }))
                .show();
    }

    private void setTextIfExists(int viewId, String text) {
        TextView tv = findViewById(viewId);
        if (tv != null) {
            tv.setText(text != null ? text : "");
        }
    }

    private void showMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "게시물 수정");
        popup.getMenu().add(0, 2, 1, "게시물 삭제");
        popup.setOnMenuItemClickListener(item -> {
            if (postId == -1) {
                Toast.makeText(this, "확인용 화면이라 수정·삭제할 수 없어요", Toast.LENGTH_SHORT).show();
            } else if (item.getItemId() == 1) {
                Intent intent = new Intent(this, PostWriteActivity.class);
                intent.putExtra("post_id", postId);
                startActivity(intent);
            } else {
                showDeleteDialog();
            }
            return true;
        });
        popup.show();
    }

    private void showDeleteDialog() {
        new AlertDialog.Builder(this)
                .setMessage("게시물을 삭제 하시겠습니까?")
                .setNegativeButton("취소", null)
                .setPositiveButton("확인", (d, w) -> {
                    DessertApplication.container(this).postRepository.delete(postId, new ApiCallback<Void>() {
                        @Override
                        public void onSuccess(Void ignored) {
                            Toast.makeText(PostDetailActivity.this, "게시글을 삭제했어요", Toast.LENGTH_SHORT).show();
                            finish();
                        }

                        @Override
                        public void onError(ApiError error) {
                            Toast.makeText(PostDetailActivity.this, error.userMessage, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}