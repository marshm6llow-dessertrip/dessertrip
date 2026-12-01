package com.example.dessertrip.ui.community;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.dessertrip.R;
import com.example.dessertrip.ui.collect.DessertApplication;
import com.example.dessertrip.ui.collect.core.network.ApiCallback;
import com.example.dessertrip.ui.collect.core.network.ApiError;

import java.util.List;

public class CommunityFragment extends Fragment {

    private View[] previewItems;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_community, container, false);

        view.findViewById(R.id.tv_more_posts).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), PostListActivity.class)));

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
                // 메인 탭에서는 조용히 무시하거나 필요 시 토스트 처리
            }
        });
    }
}