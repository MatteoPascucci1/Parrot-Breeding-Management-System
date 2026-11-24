package com.example.demo.controller;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.model.Role;
import com.example.demo.model.RoleType;
import com.example.demo.model.User;
import com.example.demo.payload.JwtResponse;
import com.example.demo.payload.LoginRequest;
import com.example.demo.payload.MessageResponse;
import com.example.demo.payload.SignupRequest;
import com.example.demo.payload.TokenRefreshRequest;
import com.example.demo.payload.TokenRefreshResponse;
import com.example.demo.repository.RoleRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.JwtUtils;
import com.example.demo.security.RefreshTokenService;
import com.example.demo.security.TokenBlacklistService;
import com.example.demo.security.UserDetailsImpl;
import com.example.demo.security.UserDetailsServiceImpl;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;




@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	
	
    @Autowired
    AuthenticationManager authenticationManager;

    @Autowired
    UserRepository userRepository;

    @Autowired
    RoleRepository roleRepository;

    @Autowired
    PasswordEncoder encoder;

    @Autowired
    JwtUtils jwtUtils;

    @Autowired
    TokenBlacklistService tokenBlacklistService;

    @Autowired
    RefreshTokenService refreshTokenService;

    @Autowired
    UserDetailsServiceImpl userDetailsService;

    
    
    
    // 1. LOGIN (POST) -> restituisce Access Token (15 min) + Refresh Token (24 ore)
    // http://localhost:8080/api/auth/login
    
    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@RequestBody LoginRequest loginRequest) {

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginRequest.getUsername(), loginRequest.getPassword()));

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtUtils.generateJwtToken(authentication);

        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        List<String> roles = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());

        String refreshToken = refreshTokenService.createRefreshToken(userDetails.getUsername());

        return ResponseEntity.ok(new JwtResponse(
                jwt,
                refreshToken,
                userDetails.getId(),
                userDetails.getUsername(),
                roles));
    }

    
    
    // 2. REGISTER (POST)
    // http://localhost:8080/api/auth/register
    
    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody SignupRequest signUpRequest) {

        if (signUpRequest.getUsername() == null || signUpRequest.getUsername().isBlank() ||
                signUpRequest.getPassword() == null || signUpRequest.getPassword().isBlank()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Username and password are mandatory!"));
        }

        if (userRepository.findByUsername(signUpRequest.getUsername()).isPresent()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Error: Username already in use!"));
        }

        User user = new User();
        user.setUsername(signUpRequest.getUsername());
        user.setPassword(encoder.encode(signUpRequest.getPassword()));

        Set<String> strRoles = signUpRequest.getRole();
        Set<Role> roles = new HashSet<>();

        if (strRoles == null || strRoles.isEmpty()) {
            Role guestRole = roleRepository.findByName(RoleType.ROLE_GUEST)
                    .orElseThrow(() -> new RuntimeException("Error: GUEST role not found in the database."));
            roles.add(guestRole);
        } else {
            for (String role : strRoles) {
                if (role == null) {
                    return ResponseEntity.badRequest()
                            .body(new MessageResponse("Error: Role value cannot be null. Allowed values: guest, member, admin."));
                }

                switch (role.toLowerCase()) {
                    case "guest":
                        Role guestRole = roleRepository.findByName(RoleType.ROLE_GUEST)
                                .orElseThrow(() -> new RuntimeException("Error: Role GUEST not found."));
                        roles.add(guestRole);
                        break;

                    case "member":
                        Role guestForMember = roleRepository.findByName(RoleType.ROLE_GUEST)
                                .orElseThrow(() -> new RuntimeException("Error: Role GUEST not found."));
                        roles.add(guestForMember);
                        user.setMemberPending(true);
                        break;

                    case "admin":
                        Role adminRole = roleRepository.findByName(RoleType.ROLE_ADMINISTRATOR)
                                .orElseThrow(() -> new RuntimeException("Error: Role ADMINISTRATOR not found."));
                        roles.add(adminRole);
                        break;

                    default:
                        return ResponseEntity.badRequest()
                                .body(new MessageResponse("Error: Invalid role '" + role + "'. Allowed values are only: guest, member, admin."));
                }
            }
        }

        user.setRoles(roles);
        userRepository.save(user);

        if (user.isMemberPending()) {
            return ResponseEntity.ok(new MessageResponse(
                    "Registered as GUEST! Your request to become a MEMBER is pending administrator approval."));
        }

        return ResponseEntity.ok(new MessageResponse("User registered successfully!"));
    }

    
    
    // 3. REFRESH (POST) -> rinnova l'Access Token usando il Refresh Token (con rotazione single-use)
    // http://localhost:8080/api/auth/refresh
    
    @PostMapping("/refresh")
    public ResponseEntity<?> refreshToken(@Valid @RequestBody TokenRefreshRequest request) {
        String requestRefreshToken = request.getRefreshToken();

        Optional<String> usernameOpt = refreshTokenService.consumeAndGetUsername(requestRefreshToken);
        if (usernameOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new MessageResponse("Error: Refresh token is invalid, already used, or expired. Please log in again."));
        }

        String username = usernameOpt.get();
        UserDetails userDetails = userDetailsService.loadUserByUsername(username);
        List<String> roles = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());

        String newAccessToken = jwtUtils.generateTokenFromUsername(username, roles);
        String newRefreshToken = refreshTokenService.createRefreshToken(username);

        return ResponseEntity.ok(new TokenRefreshResponse(newAccessToken, newRefreshToken));
    }
    
    

    // 4. LOGOUT (POST) -> invalida sia l'Access Token (blacklist) sia il Refresh Token dell'utente
    // http://localhost:8080/api/auth/logout
    
    @PostMapping("/logout")
    public ResponseEntity<?> logoutUser(HttpServletRequest request) {
        String headerAuth = request.getHeader("Authorization");

        if (StringUtils.hasText(headerAuth) && headerAuth.startsWith("Bearer ")) {
            String jwt = headerAuth.substring(7);
            String username = jwtUtils.getUserNameFromJwtToken(jwt);
            Date expiryDate = jwtUtils.getExpirationDateFromJwtToken(jwt);

            tokenBlacklistService.blacklistToken(jwt, expiryDate);
            refreshTokenService.deleteByUsername(username);
            SecurityContextHolder.clearContext();

            return ResponseEntity.ok(new MessageResponse("User logged out successfully! Access and refresh tokens invalidated."));
        }

        return ResponseEntity.badRequest().body(new MessageResponse("Error: No valid Bearer token found."));
    }
    
    
    
}