package com.example.travel.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.travel.common.BusinessException;
import com.example.travel.common.PageResult;
import com.example.travel.dto.ScenicRequest;
import com.example.travel.entity.Scenic;
import com.example.travel.mapper.ScenicMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;

@Service
public class ScenicService {
    private final ScenicMapper scenicMapper;

    public ScenicService(ScenicMapper scenicMapper) {
        this.scenicMapper = scenicMapper;
    }

    public PageResult<Scenic> publicPage(long current, long size, String keyword, String type,
                                         String province, String sort) {
        return page(current, size, keyword, type, province, sort, true);
    }

    public PageResult<Scenic> adminPage(long current, long size, String keyword, String type, String province) {
        return page(current, size, keyword, type, province, "", false);
    }

    private PageResult<Scenic> page(long current, long size, String keyword, String type,
                                    String province, String sort, boolean publicOnly) {
        Page<Scenic> page = new Page<>(current, Math.min(size, 100));
        QueryWrapper<Scenic> query = new QueryWrapper<>();
        if (publicOnly) {
            query.eq("status", 1);
        }
        if (StringUtils.hasText(keyword)) {
            query.and(wrapper -> wrapper.like("name", keyword).or().like("intro", keyword)
                    .or().like("city", keyword).or().like("province", keyword));
        }
        if (StringUtils.hasText(type)) {
            query.eq("type", type);
        }
        if (StringUtils.hasText(province)) {
            query.eq("province", province);
        }
        if ("priceAsc".equals(sort)) {
            query.orderByAsc("price");
        } else if ("priceDesc".equals(sort)) {
            query.orderByDesc("price");
        } else if ("views".equals(sort)) {
            query.orderByDesc("views");
        } else {
            query.orderByDesc("create_time");
        }
        Page<Scenic> result = scenicMapper.selectPage(page, query);
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    public Scenic detail(Long id) {
        Scenic scenic = scenicMapper.selectById(id);
        if (scenic == null || !Integer.valueOf(1).equals(scenic.getStatus())) {
            throw new BusinessException("景点不存在或暂未开放");
        }
        scenicMapper.update(null, new UpdateWrapper<Scenic>().eq("id", id).setSql("views = views + 1"));
        return scenicMapper.selectById(id);
    }

    public List<Scenic> hot() {
        return scenicMapper.selectList(new QueryWrapper<Scenic>().eq("status", 1)
                .orderByDesc("views").last("LIMIT 6"));
    }

    public Map<String, Object> filters(boolean publicOnly) {
        QueryWrapper<Scenic> query = new QueryWrapper<Scenic>().select("province", "type");
        if (publicOnly) query.eq("status", 1);
        List<Scenic> rows = scenicMapper.selectList(query);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("provinces", rows.stream().map(Scenic::getProvince).filter(StringUtils::hasText).distinct().sorted().collect(Collectors.toList()));
        result.put("types", rows.stream().map(Scenic::getType).filter(StringUtils::hasText).distinct().sorted().collect(Collectors.toList()));
        result.put("total", rows.size());
        return result;
    }

    public Scenic getForOrder(Long id) {
        Scenic scenic = scenicMapper.selectById(id);
        if (scenic == null || !Integer.valueOf(1).equals(scenic.getStatus())) {
            throw new BusinessException("景点不存在或已下架");
        }
        return scenic;
    }

    public Scenic publicInfo(Long id) {
        Scenic scenic = scenicMapper.selectById(id);
        return scenic != null && Integer.valueOf(1).equals(scenic.getStatus()) ? scenic : null;
    }

    public Scenic create(ScenicRequest request) {
        Scenic scenic = fromRequest(request);
        scenic.setViews(0L);
        scenic.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        scenicMapper.insert(scenic);
        return scenic;
    }

    public Scenic update(ScenicRequest request) {
        if (request.getId() == null) {
            throw new BusinessException("景点编号不能为空");
        }
        Scenic scenic = scenicMapper.selectById(request.getId());
        if (scenic == null) {
            throw new BusinessException("景点不存在");
        }
        Scenic next = fromRequest(request);
        next.setId(request.getId());
        next.setViews(scenic.getViews());
        next.setStatus(request.getStatus() == null ? scenic.getStatus() : request.getStatus());
        scenicMapper.updateById(next);
        return scenicMapper.selectById(request.getId());
    }

    public void delete(Long id) {
        if (scenicMapper.deleteById(id) == 0) {
            throw new BusinessException("景点不存在");
        }
    }

    public void updateStatus(Long id, Integer status) {
        Scenic scenic = scenicMapper.selectById(id);
        if (scenic == null) {
            throw new BusinessException("景点不存在");
        }
        scenic.setStatus(status);
        scenicMapper.updateById(scenic);
    }

    private Scenic fromRequest(ScenicRequest request) {
        Scenic scenic = new Scenic();
        scenic.setName(request.getName());
        scenic.setProvince(request.getProvince());
        scenic.setCity(request.getCity());
        scenic.setAddress(request.getAddress());
        scenic.setType(request.getType());
        scenic.setPrice(request.getPrice());
        scenic.setIntro(request.getIntro());
        scenic.setImage(request.getImage());
        scenic.setOpenTime(request.getOpenTime());
        return scenic;
    }
}
