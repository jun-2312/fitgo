package com.gs.fitgo.common.api.dto;

/** 训练照片/视频上传结果：只保存私有 key，访问走带时效签名的 URL。 */
public class PhotoUploadDTO {

    /** 私有对象 key（落库到 t_set_record.photo_key） */
    public String key;
    /** 带时效签名的私有读取地址（≤ download-ttl） */
    public String url;
    /** 原始文件名（仅用于回显，不参与路径拼接） */
    public String name;
    public String contentType;
    /** IMAGE / VIDEO */
    public String mediaType;
    /** 文件字节数 */
    public Integer size;

    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public String getMediaType() { return mediaType; }
    public void setMediaType(String mediaType) { this.mediaType = mediaType; }
    public Integer getSize() { return size; }
    public void setSize(Integer size) { this.size = size; }
}
