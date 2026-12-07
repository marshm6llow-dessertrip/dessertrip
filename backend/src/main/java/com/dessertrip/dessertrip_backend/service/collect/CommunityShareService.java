package com.dessertrip.dessertrip_backend.service.collect;

import com.dessertrip.dessertrip_backend.entity.collect.Post;
import com.dessertrip.dessertrip_backend.entity.collect.PostCategory;
import com.dessertrip.dessertrip_backend.repository.collect.PostCategoryRepository;
import com.dessertrip.dessertrip_backend.repository.collect.PostRepository;
import com.dessertrip.dessertrip_backend.entity.collect.Dessert;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.dessertrip.dessertrip_backend.common.ApiException;
import com.dessertrip.dessertrip_backend.common.ErrorCode;
import com.dessertrip.dessertrip_backend.dto.collect.TastingNoteShareResponse;
import com.dessertrip.dessertrip_backend.entity.collect.User;
import com.dessertrip.dessertrip_backend.repository.collect.DessertRepository;

/**
 * "커뮤니티에 공유하기": 테이스팅 노트의 내용을 복사해 게시글(post) 한 개를 만든다.
 * 게시글은 공유한 시점의 스냅샷이다. 노트를 나중에 고치거나 지워도 게시글은 바뀌지 않고, 이미 공유된 노트는 다시 공유해도 새 게시글을 만들지 않는다.
 * 별도 "공유 여부" 컬럼은 없다: 테이스팅 노트 게시글이 있으면 공유 중이다.
 * 제목은 API 문서 규칙대로 "{작성자 닉네임}님이 테이스팅 노트를 작성했어요!" 이다.
 */
@Service
public class CommunityShareService {

    static final String TASTING_NOTE = "테이스팅 노트";

    private final PostRepository postRepository;
    private final PostCategoryRepository postCategoryRepository;
    private final DessertRepository dessertRepository;
    public CommunityShareService(PostRepository postRepository, PostCategoryRepository postCategoryRepository, DessertRepository dessertRepository) {
        this.postRepository = postRepository;
        this.postCategoryRepository = postCategoryRepository;
        this.dessertRepository = dessertRepository;
    }

    /** 노트를 저장한 뒤 "공유하기"가 켜져 있으면 호출: 아직 게시글이 없을 때만 스냅샷 게시글을 만든다. */
    @Transactional
    public void shareIfAbsent(Dessert dessert, String authorName) {
        PostCategory category = tastingNoteCategory();
        if (postRepository.existsByDessertIdAndPostCategory(dessert.getId(), category)) return;
        Post post = new Post(dessert.getUserId(), category, buildAutoTitle(authorName, dessert));
        post.copyFrom(dessert);
        postRepository.save(post);
    }

    /** 단독 API(POST /api/v1/tasting-notes/{noteId}/share)용 공유 실행 및 결과 반환 */
    @Transactional
    public TastingNoteShareResponse shareNote(Integer noteId, User author) {
        Dessert dessert = dessertRepository.findById(noteId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "테이스팅 노트를 찾을 수 없습니다."));

        if (!dessert.getUserId().equals(author.getId())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "본인의 테이스팅 노트만 공유할 수 있습니다.");
        }

        PostCategory category = tastingNoteCategory();
        List<Post> existing = postRepository.findByDessertIdAndPostCategory(dessert.getId(), category);

        Post post;
        if (!existing.isEmpty()) {
            post = existing.get(0);
        } else {
            Post created = new Post(dessert.getUserId(), category, buildAutoTitle(author.getName(), dessert));
            created.copyFrom(dessert);
            post = postRepository.save(created);
        }

        return new TastingNoteShareResponse(
                post.getId(),
                category.getId(),
                dessert.getId(),
                post.getPostTitle(),
                post.getPostText(),
                post.getCreatedAt(),
                "테이스팅 노트가 커뮤니티에 공유되었습니다."
        );
    }

    /** 게시글이 이 파일(이미지)을 쓰고 있는지 */
    @Transactional(readOnly = true)
    public boolean usesImage(String fileName) {
        return postRepository.isImageInUse(fileName);
    }

    /** 게시글이 이 스티커를 쓰고 있는지 */
    @Transactional(readOnly = true)
    public boolean usesSticker(Integer stickerId) {
        return postRepository.existsByStickerId(stickerId);
    }

    @Transactional(readOnly = true)
    public boolean isShared(Dessert dessert) {
        return postCategoryRepository.findByName(TASTING_NOTE)
                .map(c -> postRepository.existsByDessertIdAndPostCategory(dessert.getId(), c))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public Set<Integer> sharedDessertIds(Integer userId) {
        return postCategoryRepository.findByName(TASTING_NOTE)
                .map(c -> new HashSet<>(postRepository.findSharedDessertIds(userId, c)))
                .orElseGet(HashSet::new);
    }

    private PostCategory tastingNoteCategory() {
        return postCategoryRepository.findByName(TASTING_NOTE)
                .orElseGet(() -> postCategoryRepository.save(new PostCategory(TASTING_NOTE, "테이스팅 노트를 커뮤니티에 공유한 글")));
    }
    private String buildAutoTitle(String authorName, Dessert dessert) {
        String dessertName = dessert.getName();
        if (dessertName != null && !dessertName.isBlank() && !Dessert.UNNAMED.equals(dessertName)) {
            return authorName + "님의 " + dessertName.trim() + " 테이스팅 노트";
        }
        return authorName + "님이 테이스팅 노트를 작성했어요!";
    }
}
