package com.livemenu.security;

import java.util.UUID;

public record OwnerPrincipal(UUID ownerId, UUID restaurantId, String email, int tokenVersion) {}
