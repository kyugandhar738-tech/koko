package com.livemenu.service;

import com.livemenu.config.LiveMenuProperties;
import com.livemenu.domain.Owner;
import com.livemenu.domain.Restaurant;
import com.livemenu.repository.OwnerRepository;
import com.livemenu.repository.RestaurantRepository;
import com.livemenu.security.JwtService;
import com.livemenu.security.OwnerPrincipal;
import com.livemenu.web.ApiException;
import com.livemenu.web.dto.AuthDtos.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final OwnerRepository ownerRepository;
    private final RestaurantRepository restaurantRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LiveMenuProperties properties;

    public AuthService(OwnerRepository ownerRepository,
                       RestaurantRepository restaurantRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       LiveMenuProperties properties) {
        this.ownerRepository = ownerRepository;
        this.restaurantRepository = restaurantRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.properties = properties;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String configuredInvite = properties.inviteCode();
        if (configuredInvite == null || configuredInvite.isBlank()
                || !MessageDigest.isEqual(
                        configuredInvite.trim().getBytes(StandardCharsets.UTF_8),
                        req.inviteCode().trim().getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Invalid invite code");
        }

        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (ownerRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        UUID ownerId = UUID.randomUUID();
        Owner owner = new Owner(ownerId, email, passwordEncoder.encode(req.password()));
        ownerRepository.save(owner);

        UUID restaurantId = UUID.randomUUID();
        String slug = generateUniqueSlug(req.restaurantName());
        Restaurant restaurant = new Restaurant(restaurantId, ownerId, slug, req.restaurantName().trim());
        restaurantRepository.save(restaurant);

        String token = jwtService.generateToken(ownerId, restaurantId, email, owner.getTokenVersion());
        return new AuthResponse(token, ownerId, restaurantId, slug);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        Owner owner = ownerRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!passwordEncoder.matches(req.password(), owner.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        Restaurant restaurant = restaurantRepository.findByOwnerId(owner.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Restaurant not found for owner"));

        String token = jwtService.generateToken(owner.getId(), restaurant.getId(), owner.getEmail(), owner.getTokenVersion());
        return new AuthResponse(token, owner.getId(), restaurant.getId(), restaurant.getSlug());
    }

    @Transactional(readOnly = true)
    public MeResponse me(OwnerPrincipal principal) {
        Restaurant restaurant = restaurantRepository.findById(principal.restaurantId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Restaurant not found"));
        return new MeResponse(principal.ownerId(), principal.email(), restaurant.getId(), restaurant.getSlug());
    }

    private String generateUniqueSlug(String restaurantName) {
        String base = restaurantName.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (base.isBlank()) {
            base = "restaurant";
        }
        if (base.length() > 60) {
            base = base.substring(0, 60).replaceAll("-+$", "");
        }
        String candidate;
        do {
            String suffix = Integer.toHexString(0x1000 + RANDOM.nextInt(0xEFFF));
            candidate = base + "-" + suffix;
        } while (restaurantRepository.existsBySlug(candidate));
        return candidate;
    }
}
