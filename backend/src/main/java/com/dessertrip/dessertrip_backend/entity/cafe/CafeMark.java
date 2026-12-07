package com.dessertrip.dessertrip_backend.entity.cafe;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/** 카페 북마크 (cafe_mark). 해제하면 행을 실제로 지운다. (담당: 배시온) */
@Entity
@Table(name = "cafe_mark",
        uniqueConstraints = @UniqueConstraint(name = "uq_cafe_mark", columnNames = {"user_id", "cafe_id"}))
public class CafeMark {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "cafe_id", nullable = false)
    private Integer cafeId;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    protected CafeMark() { }

    public CafeMark(Integer userId, Integer cafeId) {
        this.userId = userId;
        this.cafeId = cafeId;
    }

    public Integer getId() { return id; }
    public Integer getUserId() { return userId; }
    public Integer getCafeId() { return cafeId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
