package vn.iotstar.service;

import vn.iotstar.dto.UserDTO;

import java.util.List;
import java.util.Optional;

public interface UserService {
    Optional<UserDTO> findByEmail(String email);

    List<UserDTO> findAll();

    long countUsers();
}
