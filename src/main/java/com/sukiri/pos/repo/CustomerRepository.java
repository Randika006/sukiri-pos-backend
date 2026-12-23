package com.sukiri.pos.repo;

import com.sukiri.pos.entity.Customer;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

	/**
	 * @param name part of the name, or an empty string for all
	 * @param phoneStart start of the phone number, or an empty string when the search is not a number
	 * @param phonePart digits from anywhere in the phone number, or an empty string in the same case
	 */
	@Query("""
			select c from Customer c
			where (locate(:name, c.name) > 0
			    or (:phoneStart <> '' and locate(:phoneStart, c.phone) = 1)
			    or (:phonePart <> '' and locate(:phonePart, c.phone) > 0))
			  and (:includeInactive = true or c.active = true)
			order by c.name, c.id""")
	Page<Customer> search(String name, String phoneStart, String phonePart, boolean includeInactive, Pageable page);

	Optional<Customer> findByPhone(String phone);

}
