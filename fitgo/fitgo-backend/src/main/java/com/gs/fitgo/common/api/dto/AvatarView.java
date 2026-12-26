package com.gs.fitgo.common.api.dto;

/**
 * 本人头像结果（POST/DELETE /api/v1/account/avatar）。
 * 只返回头像对象 key 与带时效签名的私有读取地址，不生成永久公开链接。
 */
public class AvatarView {

    /** 头像对象 key；已移除头像时为 null。 */
    public String avatarKey;
    /** 带时效签名的头像读取地址；未设置头像时为空串。 */
    public String avatarUrl;

    public String getAvatarKey() { return avatarKey; }
    public void setAvatarKey(String v) { this.avatarKey = v; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String v) { this.avatarUrl = v; }
}
