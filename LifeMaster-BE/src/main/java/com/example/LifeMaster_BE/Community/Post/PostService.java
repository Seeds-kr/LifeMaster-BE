package com.example.LifeMaster_BE.Community.Post;

import com.example.LifeMaster_BE.Community.Post.Dto.AllPostsDto;
import com.example.LifeMaster_BE.Community.Post.Dto.PostCreateRequest;
import com.example.LifeMaster_BE.Community.Post.Dto.PostCreateResponse;
import com.example.LifeMaster_BE.Community.Post.Dto.PostGetResponse;
import com.example.LifeMaster_BE.Community.Post.Like.PostLikeEntity;
import com.example.LifeMaster_BE.Community.Post.Like.PostLikeRepository;
import com.example.LifeMaster_BE.Exception.CustomException.ForbiddenActionException;
import com.example.LifeMaster_BE.FunctionManager.ToDoList.TodoRepository;
import com.example.LifeMaster_BE.UserManager.Member.MemberEntity;
import com.example.LifeMaster_BE.UserManager.Member.MemberRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
public class PostService {

    private final PostRepository postRepository;
    private final PostLikeRepository likeRepository;
    private final MemberRepository memberRepository;
    private final TodoRepository todoRepository;

    public List<AllPostsDto> getAllPosts(Long memberId, PostType type) {
        List<PostEntity> posts = postRepository.findByType(type, Sort.by(Sort.Direction.DESC, "createdAt"));

        List<Long> postIds = posts.stream()
                .map(PostEntity::getId)
                .toList();

        List<PostLikeEntity> userLikes = likeRepository.findByMemberIdAndPostIdIn(memberId, postIds);

        Set<Long> likedPostIds = userLikes.stream()
                .map(like -> like.getPost().getId())
                .collect(Collectors.toSet());

        return posts.stream()
                .map(post -> new AllPostsDto(
                        post.getId(),
                        post.getTitle(),
                        post.getMember().getNickname(),
                        post.getViewCount(),
                        post.getCommentCount(),
                        post.getLikes().size(),
                        post.getCreatedAt(),
                        likedPostIds.contains(post.getId())
                ))
                .toList();
    }

    public PostGetResponse getPost(Long postId, Long memberId){
        PostEntity post = postRepository.findById(postId)
                .orElseThrow(() -> new EntityNotFoundException("Post not found"));
        boolean liked = likeRepository.existsByMemberIdAndPostId(memberId, postId);
        PostGetResponse response = new PostGetResponse(
                post.getTitle(),
                post.getContent(),
                post.getFile(),
                post.getType(),
                post.getMember().getId(),
                post.getMember().getNickname(),
                liked,
                post.getViewCount(),
                post.getLikes().size(),
                memberId.equals(post.getMember().getId()),
                post.getCalendarShared(),
                post.getCreatedAt()
        );

        // 게시글 조회 시 조회수 증가 (DB 반영)
        postRepository.increaseViewCount(postId);
        postRepository.save(post); // 변경 감지를 위한 저장
        return response;
    }

    public PostCreateResponse createPost(PostCreateRequest postDto, Long memberId) {
        String title = postDto.getTitle();
        String content = postDto.getContent();
        String fileUrl = postDto.getFile();
        PostType type = postDto.getType();
        Boolean calendarShared = postDto.getCalendarShared();

        MemberEntity member = memberRepository.findById(memberId)
                .orElseThrow(() -> new EntityNotFoundException("Member not found"));

        PostEntity postEntity = new PostEntity(title, content, fileUrl, type, calendarShared);
        PostEntity postEntity1 = postEntity.toBuilder()
                .member(member)
                .build();
        postRepository.save(postEntity1);
        return new PostCreateResponse(postEntity1.getId(), title, content,
                fileUrl, type, calendarShared);
    }

    public PostCreateResponse updatePost(Long postId, PostCreateRequest postDto, Long memberId){

        String title = postDto.getTitle();
        String content = postDto.getContent();
        String fileUrl = postDto.getFile();
        Boolean calendarShared = postDto.getCalendarShared();
        PostEntity postEntity = postRepository.findByIdAndMemberId(postId, memberId)
                .orElseThrow(() -> new ForbiddenActionException("본인 게시글만 수정할 수 있습니다."));

        postEntity.updatePost(title, content, fileUrl, calendarShared);
        postRepository.save(postEntity);

        return new PostCreateResponse(postEntity.getId(), title, content,
                fileUrl, postEntity.getType(), calendarShared);
    }

    public void deletePost(Long postId, Long memberId){
        PostEntity postEntity = postRepository.findByIdAndMemberId(postId, memberId)
                .orElseThrow(() -> new ForbiddenActionException("본인 게시글만 삭제할 수 있습니다."));

        postRepository.delete(postEntity);
    }

    @Transactional(readOnly = true)
    public List<AllPostsDto> getPopularPosts(Long memberId) {
        List<PostEntity> popularPosts = postRepository.findTop2ByOrderByViewCountDesc();
        if (popularPosts.isEmpty()) {
            return List.of();
        }

        List<Long> popularPostIds = popularPosts.stream().map(PostEntity::getId).toList();
        List<PostLikeEntity> userLikes = likeRepository.findByMemberIdAndPostIdIn(memberId, popularPostIds);
        Set<Long> likedPostIds = userLikes.stream()
                .map(like -> like.getPost().getId())
                .collect(Collectors.toSet());

        return popularPosts.stream()
                .map(post -> new AllPostsDto(
                        post.getId(),
                        post.getTitle(),
                        post.getMember().getNickname(),
                        post.getViewCount(),
                        post.getCommentCount(),
                        post.getLikes().size(),
                        post.getCreatedAt(),
                        likedPostIds.contains(post.getId())
                ))
                .toList();
    }
}
