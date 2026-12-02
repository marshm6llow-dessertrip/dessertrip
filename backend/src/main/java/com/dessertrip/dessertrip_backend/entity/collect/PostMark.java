package com.dessertrip.dessertrip_backend.entity.collect;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "post_mark",
        uniqueConstraints = @UniqueConstraint(name = "uq_post_mark", columnNames = {"user_id", "post_id"})
)
public class PostMark {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "post_id", nullable = false)
    private Integer postId;

    @Column(name = "created_at", nullable = false, updatable = false, insertable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    protected PostMark() { }

    public PostMark(Integer userId, Integer postId) {
        this.userId = userId;
        this.postId = postId;
    }

    public Integer getId() { return id; }
    public Integer getUserId() { return userId; }
    public Integer getPostId() { return postId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}