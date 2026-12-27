package io.github.akarshanreal.shawty.dtos;

import io.github.akarshanreal.shawty.enums.Pfp;
import io.github.akarshanreal.shawty.enums.Role;
import io.github.akarshanreal.shawty.models.User;

public record UserResponse(Long id, String username, String email, Role role, Pfp pfp) {

    public static UserResponse from(User user) {
        Role role = user.getRole() == null ? Role.USER : user.getRole();
        Pfp pfp = user.getPfp() == null ? Pfp.DEFAULT : user.getPfp();

        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), role, pfp);
    }
}

