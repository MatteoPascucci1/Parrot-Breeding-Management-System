package com.example.demo.security;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;





@Service
public class RefreshTokenService {
	
	

    @Value("${parrot.app.jwtRefreshExpirationMs}")
    private Long refreshTokenDurationMs;

    
    
    public static class RefreshTokenData {
    	
    
        private final String username;
        private final Instant expiryDate;

        
        public RefreshTokenData(String username, Instant expiryDate) {
            this.username = username;
            this.expiryDate = expiryDate;
        }

        public String getUsername() {
            return username;
        }

        public Instant getExpiryDate() {
            return expiryDate;
        }
    }
    
    

    // Mappa thread-safe in RAM: chiave = stringa UUID del refresh token, valore = dati utente e scadenza
    private final Map<String, RefreshTokenData> refreshTokens = new ConcurrentHashMap<>();

    
    
    public String createRefreshToken(String username) {
        Instant now = Instant.now();
        // Rimuove eventuali refresh token già scaduti
        refreshTokens.entrySet().removeIf(entry -> entry.getValue().getExpiryDate().isBefore(now));

        String token = UUID.randomUUID().toString();
        refreshTokens.put(token, new RefreshTokenData(username, now.plusMillis(refreshTokenDurationMs)));
        return token;
    }

    
    
    // Verifica il refresh token, lo invalida (single-use) e restituisce lo username associato
    public Optional<String> consumeAndGetUsername(String token) {
        RefreshTokenData data = refreshTokens.remove(token); // Rimozione immediata: uso singolo
        if (data == null) {
            return Optional.empty();
        }
        if (data.getExpiryDate().isBefore(Instant.now())) {
            return Optional.empty();
        }
        return Optional.of(data.getUsername());
    }

    
    
    // Invalida tutti i refresh token di un utente (usato durante il logout)
    public void deleteByUsername(String username) {
        refreshTokens.entrySet().removeIf(entry -> entry.getValue().getUsername().equals(username));
    }
    
    
}