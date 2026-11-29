package com.blip.fleetproof.platform.userManagement.interfaces.rest;

import com.blip.fleetproof.platform.userManagement.domain.model.commands.CreateUserCommand;
import com.blip.fleetproof.platform.userManagement.domain.model.commands.UpdateUserProfileCommand;
import com.blip.fleetproof.platform.userManagement.domain.model.aggregates.User;
import com.blip.fleetproof.platform.userManagement.domain.services.UserQueryService;
import com.blip.fleetproof.platform.userManagement.domain.services.UserCommandService;
import com.blip.fleetproof.platform.userManagement.domain.model.valueobjects.AccountType;
import com.blip.fleetproof.platform.userManagement.interfaces.rest.resources.CreateUserResource;
import com.blip.fleetproof.platform.userManagement.interfaces.rest.resources.UpdateUserResource;
import com.blip.fleetproof.platform.userManagement.interfaces.rest.resources.UserResource;
import com.blip.fleetproof.platform.userManagement.interfaces.rest.resources.SignInResource;
import com.blip.fleetproof.platform.userManagement.interfaces.rest.transform.UserResourceAssembler;
import com.blip.fleetproof.platform.shared.infrastructure.security.JwtService;
import com.blip.fleetproof.platform.shared.infrastructure.security.PasswordService;
import com.blip.fleetproof.platform.shared.interfaces.rest.security.RequestIdentity;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/v1/users")
public class UsersController {
    private final UserCommandService commandService;
    private final UserQueryService queryService;
    private final UserResourceAssembler assembler;
    private final JwtService jwtService;
    private final PasswordService passwordService;

    public UsersController(UserCommandService commandService, UserQueryService queryService,
                           UserResourceAssembler assembler, JwtService jwtService,
                           PasswordService passwordService) {
        this.commandService = commandService;
        this.queryService = queryService;
        this.assembler = assembler;
        this.jwtService = jwtService;
        this.passwordService = passwordService;
    }

    @GetMapping
    public List<UserResource> getUsers(HttpServletRequest request) {
        var userId = RequestIdentity.userId(request);
        return queryService.handle().stream().filter(user -> user.getId().equals(userId))
                .map(assembler::toResource).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AuthenticationResource create(@Valid @RequestBody CreateUserResource resource) {
        var user = commandService.handle(new CreateUserCommand(
                resource.name(), resource.email(), resource.organization(), parseAccountType(resource.accountType()),
                passwordService.encode(resource.password())));
        return authentication(user);
    }

    @PostMapping("/sign-in")
    public AuthenticationResource signIn(@Valid @RequestBody SignInResource resource) {
        User user = queryService.handle(resource.email())
                .filter(candidate -> passwordService.matches(resource.password(), candidate.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        return authentication(user);
    }

    @PatchMapping("/{id}")
    public UserResource update(@PathVariable Long id, @RequestBody UpdateUserResource resource,
                               HttpServletRequest request) {
        RequestIdentity.requireOwner(request, id);
        return assembler.toResource(commandService.handle(id,
                new UpdateUserProfileCommand(resource.name(), resource.organization())));
    }

    private AuthenticationResource authentication(User user) {
        var token = jwtService.issue(user.getId(), user.getEmail());
        return new AuthenticationResource(assembler.toResource(user), token.value(), "Bearer", token.expiresIn());
    }

    public record AuthenticationResource(UserResource user, String accessToken, String tokenType, long expiresIn) {}

    private AccountType parseAccountType(String accountType) {
        if (accountType == null || accountType.isBlank()) return AccountType.PERSONAL;
        try {
            return AccountType.valueOf(accountType.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid accountType", exception);
        }
    }
}
