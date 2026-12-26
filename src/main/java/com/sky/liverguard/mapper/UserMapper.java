package com.sky.liverguard.mapper;

import com.sky.liverguard.model.entity.UserEntity;
import org.apache.ibatis.annotations.Param;

public interface UserMapper {

    UserEntity findById(@Param("id") String id);

    UserEntity findByCasdoorSub(@Param("casdoorSub") String casdoorSub);

    int insert(UserEntity user);

    int updateProfileOnLogin(UserEntity user);
}
