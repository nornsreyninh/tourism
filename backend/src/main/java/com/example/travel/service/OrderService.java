package com.example.travel.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.travel.common.AuthUtils;
import com.example.travel.common.BusinessException;
import com.example.travel.common.PageResult;
import com.example.travel.dto.OrderCreateRequest;
import com.example.travel.dto.OrderStatusRequest;
import com.example.travel.entity.Scenic;
import com.example.travel.entity.TravelOrder;
import com.example.travel.mapper.TravelOrderMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

@Service
public class OrderService {
    private static final List<String> STATUSES = Arrays.asList("PENDING", "PAID", "CANCELLED", "COMPLETED");
    private final TravelOrderMapper orderMapper;
    private final ScenicService scenicService;

    public OrderService(TravelOrderMapper orderMapper, ScenicService scenicService) {
        this.orderMapper = orderMapper;
        this.scenicService = scenicService;
    }

    public TravelOrder create(OrderCreateRequest request) {
        if (request.getVisitDate().isBefore(LocalDate.now())) {
            throw new BusinessException("游览日期不能早于今天");
        }
        Scenic scenic = scenicService.getForOrder(request.getScenicId());
        TravelOrder order = new TravelOrder();
        order.setOrderNo("TR" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + String.format("%04d", (int) (Math.random() * 10000)));
        order.setUserId(AuthUtils.currentId());
        order.setScenicId(scenic.getId());
        order.setScenicName(scenic.getName());
        order.setVisitDate(request.getVisitDate());
        order.setTicketType(org.springframework.util.StringUtils.hasText(request.getTicketType()) ? request.getTicketType().trim() : "成人票");
        order.setQuantity(request.getQuantity());
        order.setTotalPrice(scenic.getPrice().multiply(BigDecimal.valueOf(request.getQuantity())));
        order.setContactName(request.getContactName().trim());
        order.setContactPhone(request.getContactPhone().trim());
        order.setStatus("PENDING");
        orderMapper.insert(order);
        return order;
    }

    public List<TravelOrder> mine() {
        return orderMapper.selectList(new QueryWrapper<TravelOrder>()
                .eq("user_id", AuthUtils.currentId()).orderByDesc("create_time"));
    }

    public void cancel(Long id) {
        TravelOrder order = ownerOrder(id);
        if (!"PENDING".equals(order.getStatus())) {
            throw new BusinessException("只有待支付订单可以取消");
        }
        order.setStatus("CANCELLED");
        orderMapper.updateById(order);
    }

    public void pay(Long id) {
        TravelOrder order = ownerOrder(id);
        if (!"PENDING".equals(order.getStatus())) {
            throw new BusinessException("当前订单无法支付");
        }
        order.setStatus("PAID");
        orderMapper.updateById(order);
    }

    public PageResult<TravelOrder> adminPage(long current, long size, String status, String keyword,
                                             String startDate, String endDate) {
        Page<TravelOrder> page = new Page<>(current, Math.min(size, 100));
        QueryWrapper<TravelOrder> query = new QueryWrapper<>();
        if (StringUtils.hasText(status)) {
            query.eq("status", status);
        }
        if (StringUtils.hasText(keyword)) {
            query.and(wrapper -> wrapper.like("order_no", keyword).or().like("scenic_name", keyword)
                    .or().like("user_id", keyword).or().like("contact_name", keyword).or().like("contact_phone", keyword));
        }
        if (StringUtils.hasText(startDate)) {
            query.ge("create_time", startDate + " 00:00:00");
        }
        if (StringUtils.hasText(endDate)) {
            query.le("create_time", endDate + " 23:59:59");
        }
        query.orderByDesc("create_time");
        Page<TravelOrder> result = orderMapper.selectPage(page, query);
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    public void updateStatus(OrderStatusRequest request) {
        if (!STATUSES.contains(request.getStatus())) {
            throw new BusinessException("无效的订单状态");
        }
        TravelOrder order = orderMapper.selectById(request.getId());
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        order.setStatus(request.getStatus());
        orderMapper.updateById(order);
    }

    public long count() {
        return orderMapper.selectCount(null);
    }

    public List<TravelOrder> recent(int limit) {
        return orderMapper.selectList(new QueryWrapper<TravelOrder>().orderByDesc("create_time").last("LIMIT " + limit));
    }

    public List<TravelOrder> byScenic(Long scenicId) {
        return orderMapper.selectList(new QueryWrapper<TravelOrder>().eq("scenic_id", scenicId));
    }

    private TravelOrder ownerOrder(Long id) {
        TravelOrder order = orderMapper.selectOne(new QueryWrapper<TravelOrder>()
                .eq("id", id).eq("user_id", AuthUtils.currentId()));
        if (order == null) {
            throw new BusinessException("订单不存在");
        }
        return order;
    }
}
