package com.finflow.identity.iam.entity;

import java.io.Serializable;
import java.util.UUID;

import com.finflow.identity.shared.security.Role;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class UserRoleId implements Serializable {

    private UUID userId;
    private Role role;
}
