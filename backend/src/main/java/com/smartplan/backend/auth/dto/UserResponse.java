package com.smartplan.backend.auth.dto;

import com.smartplan.backend.auth.UserEntity;


public record UserResponse(Long id, String lastName, String email) {
    public static UserResponse from(UserEntity user) {
        return new UserResponse(user.getId(), user.getLastName(), user.getEmail());
    }
}