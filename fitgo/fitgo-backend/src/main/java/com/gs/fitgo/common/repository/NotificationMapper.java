package com.gs.fitgo.common.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gs.fitgo.common.domain.Notification;
import org.apache.ibatis.annotations.Mapper;

/** M-09 repository：映射附属表 t_notification（站内消息持久化）。 */
@Mapper
public interface NotificationMapper extends BaseMapper<Notification> {}
