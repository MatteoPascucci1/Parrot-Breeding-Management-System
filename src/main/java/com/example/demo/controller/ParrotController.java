package com.example.demo.controller;

import com.example.demo.model.Cage;
import com.example.demo.model.Food;
import com.example.demo.model.Parrot;
import com.example.demo.repository.FoodRepository;
import com.example.demo.repository.ParrotRepository;

import jakarta.transaction.Transactional;
import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;



@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/parrots")

public class ParrotController {

	@Autowired
    private ParrotRepository parrotRepository;
	
	@Autowired
    private FoodRepository foodRepository;

	
	
	
    // 1. CREATE (POST) (insert)
	// http://localhost:8080/api/parrots		+ body JSON
	
	@PostMapping
    @PreAuthorize("hasAnyRole('MEMBER', 'ADMINISTRATOR')")
    public Parrot createParrot(@Valid @RequestBody Parrot parrot, Authentication authentication) {
        parrot.setCreatedBy(authentication.getName());
        if (parrot.getReservationStatus() == null || parrot.getReservationStatus().isBlank()) {
            parrot.setReservationStatus("AVAILABLE");
        }
        return parrotRepository.save(parrot);
    }
    
    
    
    
    
    // 2. READ (GET by id) (select)
    // http://localhost:8080/api/parrots/{id}
    
    @GetMapping("/{id}")
    public ResponseEntity<Parrot> getParrotById(@PathVariable int id, Authentication authentication) {
        Optional<Parrot> optionalParrot = parrotRepository.findById(id);
        if (optionalParrot.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Parrot parrot = optionalParrot.get();
        if (!canViewParrot(parrot, authentication)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(parrot);
    }
    
    
    
    
    
    // 3. READ (GET all) (select) (lista con Paginazione, Filtraggio e Visibilità per Ruolo) 
    // http://localhost:8080/api/parrots (all) + ?page=0&size=5&breed=Ara (per pagination e filtering)
    
    @GetMapping
    public Page<Parrot> getAllParrots(
            @RequestParam(required = false) String breed,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) Integer ageMonths, 
            @RequestParam(required = false) Integer birthYear, 
            Pageable pageable,
            Authentication authentication) {
        
        boolean authenticated = isAuthenticated(authentication);
        boolean admin = isAdmin(authentication);
        boolean member = isMember(authentication);
        String username = authenticated ? authentication.getName() : null;
        String breedPattern = (breed != null && !breed.isBlank())
                ? "%" + breed.trim().toLowerCase() + "%"
                : null;
        String genderFilter = (gender != null && !gender.isBlank()) ? gender : null;

        return parrotRepository.findVisibleParrots(
                admin,
                member,
                username,
                breedPattern,
                genderFilter,
                ageMonths,
                birthYear,
                pageable
        );
    }    
    

    
    
    
    // 4. UPDATE (PUT) (update)
    // http://localhost:8080/api/parrots/{id}		+ body JSON
    
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MEMBER', 'ADMINISTRATOR')")
    public ResponseEntity<Parrot> updateParrot(@PathVariable int id, @Valid @RequestBody Parrot parrotDetails, Authentication authentication) {
        Optional<Parrot> optionalParrot = parrotRepository.findById(id);

        if (optionalParrot.isPresent()) {
            Parrot parrot = optionalParrot.get();

            if (!canModifyRecord(parrot.getCreatedBy(), authentication)) {
                throw new AccessDeniedException("Forbidden: You can only modify parrots created by your own account.");
            }

            parrot.setRingNumber(parrotDetails.getRingNumber());
            parrot.setBreed(parrotDetails.getBreed());
            parrot.setGender(parrotDetails.getGender());
            parrot.setAgeMonths(parrotDetails.getAgeMonths());
            parrot.setBirthYear(parrotDetails.getBirthYear());
            parrot.setCage(parrotDetails.getCage());
            parrot.setFoods(parrotDetails.getFoods());

            Parrot updatedParrot = parrotRepository.save(parrot);
            return ResponseEntity.ok(updatedParrot);
        } else {
            return ResponseEntity.notFound().build();
        }
    }
    
    
    
    
    
    // 5. UPDATE (PATCH) (update)
    // http://localhost:8080/api/parrots/{id}		+ body JSON

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('MEMBER', 'ADMINISTRATOR')")
    public ResponseEntity<Parrot> patchParrot(@PathVariable int id, @RequestBody Parrot parrotUpdates, Authentication authentication) {
        Optional<Parrot> optionalParrot = parrotRepository.findById(id);

        if (optionalParrot.isPresent()) {
            Parrot parrot = optionalParrot.get();

            if (!canModifyRecord(parrot.getCreatedBy(), authentication)) {
                throw new AccessDeniedException("Forbidden: You can only modify parrots created by your own account.");
            }

            if (parrotUpdates.getRingNumber() != null) parrot.setRingNumber(parrotUpdates.getRingNumber());
            if (parrotUpdates.getBreed() != null) parrot.setBreed(parrotUpdates.getBreed());
            if (parrotUpdates.getGender() != null) parrot.setGender(parrotUpdates.getGender());
            if (parrotUpdates.getAgeMonths() != null) parrot.setAgeMonths(parrotUpdates.getAgeMonths());
            if (parrotUpdates.getBirthYear() != null) parrot.setBirthYear(parrotUpdates.getBirthYear());
            if (parrotUpdates.getCage() != null) parrot.setCage(parrotUpdates.getCage());
            if (parrotUpdates.getFoods() != null) parrot.setFoods(parrotUpdates.getFoods());

            Parrot updatedParrot = parrotRepository.save(parrot);
            return ResponseEntity.ok(updatedParrot);
        } else {
            return ResponseEntity.notFound().build();
        }
    }
    
    

    
    
    // 6. DELETE (DELETE) (delete)
    // http://localhost:8080/api/parrots/{id}
    
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public ResponseEntity<Void> deleteParrot(@PathVariable int id) {
        if (parrotRepository.existsById(id)) {
            parrotRepository.deleteById(id);
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }
    
    

    
    
    // 7. METODO COMBINATO: PROFILO MULTI-ENTITÀ
    // Requisito: API che restituisce una risorsa combinata da più entità (almeno 2 o 3)
    // Combina: Dati del Pappagallo + Gabbia associata + Cibi associati
    // http://localhost:8080/api/parrots/{id}/details
    
    @GetMapping("/{id}/details")
    public ResponseEntity getParrotCombinedProfile(@PathVariable int id, Authentication authentication) {
        Optional<Parrot> optionalParrot = parrotRepository.findById(id);
        
        if (optionalParrot.isPresent()) {
            Parrot parrot = optionalParrot.get();
            if (!canViewParrot(parrot, authentication)) {
                return ResponseEntity.notFound().build();
            }
            
            Map<String, Object> combinedProfile = new HashMap<>();
            combinedProfile.put("parrotInfo", parrot);
            combinedProfile.put("assignedCage", parrot.getCage()); // Entità Cage collegata
            combinedProfile.put("dietaryPlan", parrot.getFoods()); // Entità Food collegate (Molti a Molti)
            
            return ResponseEntity.ok(combinedProfile);
        } else {
            return ResponseEntity.notFound().build();
        }
    }
    
    
    
    
    
    
    
    
    
    
    
    
    
    
    
    
    
    
    // 8. METODO GERARCHICO (Hierarchical Endpoint) (DOPPIO)
    // Restituisce la gabbia di un determinato pappagallo
    // http://localhost:8080/api/parrots/{id}/cage
    
    @Transactional
    @GetMapping("/{id}/cage")
    public ResponseEntity<Cage> getCageByParrot(@PathVariable int id) {
        Optional<Parrot> optionalParrot = parrotRepository.findById(id);
        if (optionalParrot.isEmpty()) return ResponseEntity.notFound().build();
        
        Cage cage = optionalParrot.get().getCage();
        if (cage == null) return ResponseEntity.noContent().build();
        
        return ResponseEntity.ok(cage);
    }

    
    
    // 9. METODO GERARCHICO (Hierarchical Endpoint) (DOPPIO)
    // Restiutisce tutti i cibi di un determinato pappagallo
    // http://localhost:8080/api/parrots/{id}/foods
    
    @Transactional
    @GetMapping("/{id}/foods")
    public ResponseEntity<List<Food>> getFoodsByParrot(@PathVariable int id) {
        Optional<Parrot> optionalParrot = parrotRepository.findById(id);
        if (optionalParrot.isEmpty()) return ResponseEntity.notFound().build();
        
        List<Food> foods = new ArrayList<>(optionalParrot.get().getFoods());
        return ResponseEntity.ok(foods);
    }

    
    
    // 10. METODO GERARCHICO (Hierarchical Endpoint) (TRIPLO) 
    // Restituisce tutte le gabbie in cui ce un determinato cibo, solo se un determinato pappagallo lo mangia
    // http://localhost:8080/api/parrots/{id}/foods/{id}/cages
    
    @Transactional
    @GetMapping("/{pId}/foods/{fId}/cages")
    public ResponseEntity<List<Cage>> getCagesForParrotFood(@PathVariable int pId, @PathVariable int fId) {
        Optional<Parrot> optionalParrot = parrotRepository.findById(pId);
        if (optionalParrot.isEmpty()) return ResponseEntity.notFound().build();
        
        // Verifica che il pappagallo mangi effettivamente quel cibo
        boolean eatsFood = false;
        for (Food f : optionalParrot.get().getFoods()) {
            if (f.getId() == fId) eatsFood = true;
        }
        if (!eatsFood) return ResponseEntity.notFound().build();
        
        // Se lo mangia, carica il cibo per ottenere le sue gabbie
        Optional<Food> optionalFood = foodRepository.findById(fId);
        if (optionalFood.isEmpty()) return ResponseEntity.notFound().build();
        
        List<Cage> cages = new ArrayList<>(optionalFood.get().getCages());
        return ResponseEntity.ok(cages);
    }
    
    
    
    // 11. METODO GERARCHICO (Hierarchical Endpoint) (TRIPLO) 
    // Restituisce tutti i cibi che mangia un determinato pappagallo, solo se si trova in una determinata gabbia (la sua) (come il metodo di Cage getFoodsByCageAndParrot)
    // http://localhost:8080/api/parrots/{id}/cage/{id}/foods
    
    @Transactional
    @GetMapping("/{parrotId}/cage/{cageId}/foods")
    public ResponseEntity<List<Food>> getFoodsByParrotAndCage(@PathVariable int parrotId, @PathVariable int cageId) {
        
        // 1. Cercamo il pappagallo nel database
        Optional<Parrot> optionalParrot = parrotRepository.findById(parrotId);
        
        if (optionalParrot.isEmpty()) {
            return ResponseEntity.notFound().build(); // 404 Not Found se il pappagallo non esiste
        }
        
        Parrot parrot = optionalParrot.get();
        
        // 2. VERIFICA GERARCHICA: Il pappagallo ha una gabbia ed è proprio la gabbia specificata nell'URL?
        if (parrot.getCage() == null || parrot.getCage().getId() != cageId) {
            // Se il pappagallo non ha una gabbia o si trova in una gabbia DIVERSA da quella nell'URL
            return ResponseEntity.notFound().build(); // 404 Not Found per inerenza di gerarchia errata
        }
        
        // 3. Se la gerarchia è valida, restituiamo la lista dei cibi associati a quel pappagallo
        return ResponseEntity.ok(parrot.getFoods());
    }
    
    
    
    
    
    
    
    
    
    
  

    // 12. (PUT) PRENOTAZIONE DA PARTE DI UN UTENTE GUEST 
    // http://localhost:8080/api/parrots/{id}/reserve
    
    @PutMapping("/{id}/reserve")
    @PreAuthorize("hasRole('GUEST')")
    public ResponseEntity<?> reserveParrot(@PathVariable int id, Authentication authentication) {
        Optional<Parrot> optionalParrot = parrotRepository.findById(id);
        if (optionalParrot.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Parrot parrot = optionalParrot.get();
        String status = parrot.getReservationStatus();

        if (status != null && !"AVAILABLE".equals(status)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "This parrot is no longer available for reservation."));
        }

        parrot.setReservationStatus("RESERVED");
        parrot.setReservedBy(authentication.getName());
        Parrot saved = parrotRepository.save(parrot);

        return ResponseEntity.ok(saved);
    }

    
  
    // 13. (PUT) CONFERMA ACQUISTO DA PARTE DELL'ADMINISTRATOR
    // http://localhost:8080/api/parrots/{id}/paid
 
    @PutMapping("/{id}/paid")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public ResponseEntity<?> markParrotAsPaid(@PathVariable int id) {
        Optional<Parrot> optionalParrot = parrotRepository.findById(id);
        if (optionalParrot.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Parrot parrot = optionalParrot.get();
        if (!"RESERVED".equals(parrot.getReservationStatus())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Only reserved parrots can be marked as paid."));
        }

        parrot.setReservationStatus("SOLD");
        parrot.setCage(null);
        Parrot saved = parrotRepository.save(parrot);

        return ResponseEntity.ok(saved);
    }

    
    
    // 14. RIFIUTO PRENOTAZIONE DA PARTE DELL'ADMINISTRATOR
    // http://localhost:8080/api/parrots/{id}/deny
    
    @PutMapping("/{id}/deny")
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    public ResponseEntity<?> denyParrotReservation(@PathVariable int id) {
        Optional<Parrot> optionalParrot = parrotRepository.findById(id);
        if (optionalParrot.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Parrot parrot = optionalParrot.get();
        if (!"RESERVED".equals(parrot.getReservationStatus())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Only reserved parrots can be denied."));
        }

        parrot.setReservationStatus("AVAILABLE");
        parrot.setReservedBy(null);
        Parrot saved = parrotRepository.save(parrot);

        return ResponseEntity.ok(saved);
    }

    // --- HELPER PRIVATI ---

    private boolean isAuthenticated(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private boolean isAdmin(Authentication authentication) {
        if (!isAuthenticated(authentication)) return false;
        return authentication.getAuthorities().stream()
                .anyMatch(auth -> auth.getAuthority().equals("ROLE_ADMINISTRATOR"));
    }

    private boolean isMember(Authentication authentication) {
        if (!isAuthenticated(authentication)) return false;
        return authentication.getAuthorities().stream()
                .anyMatch(auth -> auth.getAuthority().equals("ROLE_MEMBER"));
    }
   
    private boolean canViewParrot(Parrot parrot, Authentication authentication) {
        if (isAdmin(authentication)) {
            return true;
        }
        String status = parrot.getReservationStatus();
        if ("SOLD".equals(status)) {
            return false;
        }
        if (status == null || "AVAILABLE".equals(status)) {
            return true;
        }
        if ("RESERVED".equals(status)) {
            if (!isAuthenticated(authentication)) return false;
            if (isMember(authentication)) return true;
            return parrot.getReservedBy() != null && parrot.getReservedBy().equals(authentication.getName());
        }
        return false;
    }
    
      
    
    
    
    
    
    
    
    
    // Verifica che l'utente autenticato sia il creatore del record oppure un ADMINISTRATOR
    private boolean canModifyRecord(String createdBy, Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(auth -> auth.getAuthority().equals("ROLE_ADMINISTRATOR"));
        if (isAdmin) {
            return true;
        }
        return createdBy != null && createdBy.equals(authentication.getName());
    }
    
    
    
}