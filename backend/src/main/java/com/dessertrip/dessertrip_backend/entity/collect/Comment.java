package com.dessertrip.dessertrip_backend.entity.collect;

import jakarta.persistence.*;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

@Entity
@Table(name = "comment")
@SQLDelete(sql = "UPDATE comment SET deleted_at = NOW() WHERE id = ?")
@SQLRestriction("deleted_at IS NULL")
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "post_id", nullable = false)
    private Integer postId;

    @Column(name = "parent_comment_id")
    private Integer parentCommentId;

    @Column(name = "comment_text", nullable = false, columnDefinition = "TEXT")
    private String commentText;

    @Column(name = "created_at", nullable = false, updatable = false, insertable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    protected Comment() { }

    public Comment(Integer userId, Integer postId, Integer parentCommentId, String commentText) {
        this.userId = userId;
        this.postId = postId;
        this.parentCommentId = parentCommentId;
        this.commentText = commentText;
    }

    public Integer getId() { return id; }
    public Integer getUserId() { return userId; }
    public Integer getPostId() { return postId; }
    public Integer getParentCommentId() { return parentCommentId; }
    public String getCommentText() { return commentText; }

    public void setCommentText(String commentText) {
        this.commentText = commentText;
    }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public LocalDateTime getDeletedAt() { return deletedAt; }
}