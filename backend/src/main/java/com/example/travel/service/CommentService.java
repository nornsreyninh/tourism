package com.example.travel.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.travel.common.AuthUtils;
import com.example.travel.common.BusinessException;
import com.example.travel.dto.CommentCreateRequest;
import com.example.travel.dto.CommentReplyRequest;
import com.example.travel.entity.Comment;
import com.example.travel.entity.Scenic;
import com.example.travel.entity.TravelOrder;
import com.example.travel.mapper.CommentMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.time.LocalDate;

@Service
public class CommentService {
    private final CommentMapper commentMapper;
    private final ScenicService scenicService;
    private final OrderService orderService;

    public CommentService(CommentMapper commentMapper, ScenicService scenicService, OrderService orderService) {
        this.commentMapper = commentMapper;
        this.scenicService = scenicService;
        this.orderService = orderService;
    }

    public Comment create(CommentCreateRequest request) {
        Scenic scenic = scenicService.getForOrder(request.getScenicId());
        boolean hasVisited = orderService.byScenic(scenic.getId()).stream()
                .anyMatch(order -> AuthUtils.currentId().equals(order.getUserId())
                        && ("COMPLETED".equals(order.getStatus()) || ("PAID".equals(order.getStatus())
                        && order.getVisitDate() != null && !order.getVisitDate().isAfter(LocalDate.now()))));
        if (!hasVisited) {
            throw new BusinessException("支付且到达游览日期，或订单已完成后，才可以评价该景点");
        }
        Comment existed = commentMapper.selectOne(new QueryWrapper<Comment>()
                .eq("user_id", AuthUtils.currentId()).eq("scenic_id", request.getScenicId()));
        if (existed != null) {
            throw new BusinessException("你已经评价过该景点");
        }
        Comment comment = new Comment();
        comment.setUserId(AuthUtils.currentId());
        comment.setScenicId(request.getScenicId());
        comment.setScore(request.getScore());
        comment.setContent(request.getContent().trim());
        comment.setStatus(1);
        commentMapper.insert(comment);
        return comment;
    }

    public List<Comment> scenicComments(Long scenicId) {
        return commentMapper.selectList(new QueryWrapper<Comment>().eq("scenic_id", scenicId)
                .eq("status", 1).orderByDesc("create_time"));
    }

    public List<Comment> mine() {
        return commentMapper.selectList(new QueryWrapper<Comment>().eq("user_id", AuthUtils.currentId())
                .orderByDesc("create_time"));
    }

    public List<Comment> adminList(String keyword, Integer status) {
        QueryWrapper<Comment> query = new QueryWrapper<>();
        if (status != null) {
            query.eq("status", status);
        }
        if (StringUtils.hasText(keyword)) {
            query.and(q -> q.like("content", keyword).or().like("reply", keyword));
        }
        query.orderByDesc("create_time");
        return commentMapper.selectList(query);
    }

    public void delete(Long id) {
        if (commentMapper.deleteById(id) == 0) {
            throw new BusinessException("评价不存在");
        }
    }

    public void reply(CommentReplyRequest request) {
        Comment comment = commentMapper.selectById(request.getId());
        if (comment == null) {
            throw new BusinessException("评价不存在");
        }
        comment.setReply(request.getReply());
        if (request.getStatus() != null) {
            comment.setStatus(request.getStatus());
        }
        commentMapper.updateById(comment);
    }

    public long count() {
        return commentMapper.selectCount(null);
    }
}
