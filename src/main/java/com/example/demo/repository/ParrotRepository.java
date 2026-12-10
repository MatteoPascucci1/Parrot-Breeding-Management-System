	package com.example.demo.repository;
	
	import com.example.demo.model.Parrot;
	import org.springframework.data.domain.Page;
	import org.springframework.data.domain.Pageable;
	import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
	
	@Repository
	public interface ParrotRepository extends JpaRepository<Parrot, Integer> {
		
		// JpaRepository<Parrot, Integer> prende in input:
	    // 1. L'entità da gestire (Parrot)
	    // 2. Il tipo di dato della chiave primaria (@Id), che nel nostro caso è int (o Integer)
	    
	    // methods for filtering and pagination
	    Page<Parrot> findByBreed(String breed, Pageable pageable);
	    Page<Parrot> findByGender(String gender, Pageable pageable);
	    Page<Parrot> findByBreedAndGender(String breed, String gender, Pageable pageable);
	    Page<Parrot> findByAgeMonths(Integer ageMonths, Pageable pageable);
	    Page<Parrot> findByBirthYear(Integer birthYear, Pageable pageable);
	    
	    
	    
	    
	    	// Visibilità differenziata:
	        // - ADMINISTRATOR: vede AVAILABLE, RESERVED e SOLD
	        // - MEMBER: vede AVAILABLE e RESERVED (non vede SOLD)
	        // - GUEST loggato: vede AVAILABLE + i propri RESERVED (non vede RESERVED altrui né SOLD)
	        // - Utente sloggato: vede solo AVAILABLE (non vede RESERVED né SOLD)
	        @Query("SELECT p FROM Parrot p WHERE " +
	               "(:isAdmin = true " +
	               " OR (:isMember = true AND (p.reservationStatus IS NULL OR p.reservationStatus <> 'SOLD')) " +
	               " OR (:isAdmin = false AND :isMember = false AND (" +
	               "      (p.reservationStatus IS NULL OR p.reservationStatus = 'AVAILABLE') " +
	               "      OR (:username IS NOT NULL AND p.reservationStatus = 'RESERVED' AND p.reservedBy = :username)" +
	               "    ))" +
	               ") " +
	               "AND (:breedPattern IS NULL OR LOWER(p.breed) LIKE :breedPattern) " +
	               "AND (:gender IS NULL OR p.gender = :gender) " +
	               "AND (:ageMonths IS NULL OR p.ageMonths = :ageMonths) " +
	               "AND (:birthYear IS NULL OR p.birthYear = :birthYear)")
	        Page<Parrot> findVisibleParrots(
	                @Param("isAdmin") boolean isAdmin,
	                @Param("isMember") boolean isMember,
	                @Param("username") String username,
	                @Param("breedPattern") String breedPattern,
	                @Param("gender") String gender,
	                @Param("ageMonths") Integer ageMonths,
	                @Param("birthYear") Integer birthYear,
	                Pageable pageable);
	    
	    
	    
	}