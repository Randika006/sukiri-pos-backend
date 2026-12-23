package com.sukiri.pos.repo;

import com.sukiri.pos.entity.RecipeLine;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RecipeLineRepository extends JpaRepository<RecipeLine, Long> {

	@Query("select r from RecipeLine r join fetch r.ingredient g where r.item.id = :itemId order by g.name")
	List<RecipeLine> findByItem(Long itemId);

	/** What the items are made of, without loading the ingredients, so that they can still be locked first */
	@Query("""
			select new com.sukiri.pos.repo.RecipeQuantity(r.item.id, r.ingredient.id, r.quantity)
			from RecipeLine r where r.item.id in :itemIds""")
	List<RecipeQuantity> findQuantities(Collection<Long> itemIds);

	@Query("select distinct r.item.id from RecipeLine r where r.item.id in :itemIds")
	Set<Long> findItemIdsWithRecipe(Collection<Long> itemIds);

	/** Those that cannot be made even once from what is in stock */
	@Query("""
			select distinct r.item.id from RecipeLine r
			where r.item.id in :itemIds and r.ingredient.quantity < r.quantity""")
	Set<Long> findItemIdsOutOfStock(Collection<Long> itemIds);

	/** Names of active items made with the ingredient */
	@Query("""
			select i.name from RecipeLine r join r.item i
			where r.ingredient.id = :ingredientId and i.active = true order by i.name""")
	List<String> findActiveItemNamesUsing(Long ingredientId);

}
