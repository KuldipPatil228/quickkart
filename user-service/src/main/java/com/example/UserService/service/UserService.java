package com.example.UserService.service;

import com.example.UserService.request.UserRequest;
import com.example.UserService.request.UserUpdateRequest;
import com.example.UserService.response.UserResponse;

import java.util.List;

/**
 * Service contract for User CRUD operations.
 */
public interface UserService {

    UserResponse create(UserRequest req);

    List<UserResponse> getAll();

    UserResponse getById(Long id);

    UserResponse update(Long id, UserUpdateRequest req);

    void delete(Long id);
}
