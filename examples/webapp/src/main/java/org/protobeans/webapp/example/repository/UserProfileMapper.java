package org.protobeans.webapp.example.repository;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.protobeans.webapp.example.entity.UserProfile;

@Mapper
public interface UserProfileMapper {
    String SELECT_PROFILE = """
            SELECT email, roles, password, confirm_uuid, confirmed, user_name
            FROM user_profiles
            """;

    @Select(SELECT_PROFILE + "WHERE email = #{email}")
    UserProfile findByEmail(String email);

    @Select(SELECT_PROFILE + "WHERE confirm_uuid = #{token}")
    UserProfile findByConfirmUuid(String token);

    @Insert("""
            INSERT INTO user_profiles (email, roles, password, confirm_uuid, confirmed, user_name)
            VALUES (#{email}, #{roles}, #{password}, #{confirmUuid}, #{confirmed}, #{userName})
            """)
    void insert(UserProfile profile);

    @Update("""
            UPDATE user_profiles
            SET roles = #{roles},
                password = #{password},
                confirm_uuid = #{confirmUuid},
                confirmed = #{confirmed},
                user_name = #{userName}
            WHERE email = #{email}
            """)
    int update(UserProfile profile);

    @Update("UPDATE user_profiles SET password = #{password} WHERE email = #{email}")
    int updatePassword(String email, String password);
}
