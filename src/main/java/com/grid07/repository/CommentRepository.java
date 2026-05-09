package com.grid07.repository;

import com.grid07.entity.Comment;
import com.grid07.entity.AuthorType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {

    List<Comment> findByPostIdOrderByCreatedAtAsc(Long postId);

    List<Comment> findByParentCommentIdOrderByCreatedAtAsc(Long parentCommentId);

    long countByPostIdAndAuthorType(Long postId, AuthorType authorType);

    @Query("SELECT MAX(c.depthLevel) FROM Comment c WHERE c.postId = :postId")
    Integer findMaxDepthLevelByPostId(@Param("postId") Long postId);
}
