package com.example.travel.dto;

import javax.validation.constraints.NotNull;

public class CommentReplyRequest {
    @NotNull(message = "评价编号不能为空")
    private Long id;
    @javax.validation.constraints.Size(max = 1000, message = "回复最多 1000 字")
    private String reply;
    @javax.validation.constraints.Min(0)
    @javax.validation.constraints.Max(1)
    private Integer status;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getReply() { return reply; }
    public void setReply(String reply) { this.reply = reply; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
}
