package com.example.demo.security;

import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;




@Service
public class TokenBlacklistService {
	
	
	
    // Mappa thread-safe in RAM: chiave = token JWT, valore = data di scadenza
    private final Map<String, Date> blacklistedTokens = new ConcurrentHashMap<>();
    
    

    public void blacklistToken(String token, Date expiryDate) {
        Date now = new Date();
        // Pulisce dalla RAM eventuali token che nel frattempo sono già scaduti
        blacklistedTokens.entrySet().removeIf(entry -> entry.getValue().before(now));
        blacklistedTokens.put(token, expiryDate);
    }
    
    public boolean isTokenBlacklisted(String token) {
        Date expiryDate = blacklistedTokens.get(token);
        if (expiryDate == null) {
            return false;
        }
        if (expiryDate.before(new Date())) {
            blacklistedTokens.remove(token);
            return false;
        }
        return true;
    }
    
    
    
}