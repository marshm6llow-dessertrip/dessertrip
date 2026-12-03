package com.dessertrip.dessertrip_backend.entity.collect;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "comment_like",
        uniqueConstraints = @UniqueConstraint(name = "uq_comment_like", columnNames = {"user_id", "comment_id"})
)
public class CommentLike {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "comment_id", nullable = false)
    private Integer commentId;

    @Column(name = "created_at", nullable = false, updatable = false, insertable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    protected CommentLike() { }

    public CommentLike(Integer userId, Integer commentId) {
        this.userId = userId;
        this.commentId = commentId;
    }

    public Integer getId() { return id; }
    public Integer getUserId() { return userId; }
    public Integer getCommentId() { return commentId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}