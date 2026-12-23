package com.sukiri.pos.demo;

import static com.sukiri.pos.entity.Unit.GRAM;
import static com.sukiri.pos.entity.Unit.MILLILITRE;
import static com.sukiri.pos.entity.Unit.PIECE;

import com.sukiri.pos.entity.Unit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A made-up menu. Chicken Kottu and Seafood Fried Rice have the prices and food costs of the example in spec section 9.4,
 * so that a demonstration can show exactly those figures.
 */
final class DemoMenu {

	private DemoMenu() {
	}

	/**
	 * @param unitCost rupees for one gram, millilitre or piece
	 * @param vat whether the supplier charges VAT
	 */
	record Stock(String name, Unit unit, int lowLevel, int delivery, String unitCost, boolean vat) {
	}

	/** @param popularity how often it is ordered, compared with the others */
	record Dish(String category, String name, String price, int popularity, Map<String, Integer> recipe) {
	}

	static final List<Stock> STOCK = List.of(new Stock("Godamba roti", PIECE, 60, 300, "40", false),
			new Stock("Chicken", GRAM, 4000, 20000, "1.60", false), new Stock("Eggs", PIECE, 60, 300, "45", false),
			new Stock("Mixed vegetables", GRAM, 4000, 25000, "0.40", false),
			new Stock("Curry gravy", MILLILITRE, 3000, 15000, "0.30", false),
			new Stock("Coconut oil", MILLILITRE, 1500, 10000, "0.90", true),
			new Stock("Cheese", GRAM, 600, 3000, "3.20", true), new Stock("Basmati rice", GRAM, 5000, 25000, "0.50", true),
			new Stock("Prawns", GRAM, 2000, 8000, "2.80", false), new Stock("Cuttlefish", GRAM, 800, 4000, "2.20", false),
			new Stock("Soy sauce", MILLILITRE, 300, 2000, "0.80", true), new Stock("Egg noodles", GRAM, 2000, 10000, "0.60", true),
			new Stock("Dhal", GRAM, 800, 5000, "0.45", false), new Stock("Coconut milk", MILLILITRE, 1500, 8000, "0.50", true),
			new Stock("Tuna", GRAM, 1200, 6000, "2.00", false), new Stock("Potatoes", GRAM, 1000, 5000, "0.35", false),
			new Stock("Wheat flour", GRAM, 1000, 5000, "0.24", false), new Stock("Tea leaves", GRAM, 100, 1000, "3.00", true),
			new Stock("Milk powder", GRAM, 400, 3000, "2.60", true), new Stock("Sugar", GRAM, 600, 5000, "0.28", false),
			new Stock("Limes", PIECE, 20, 100, "25", false), new Stock("Ginger beer bottles", PIECE, 15, 72, "130", true),
			new Stock("Water bottles", PIECE, 15, 96, "70", true));

	static final List<Dish> DISHES = List.of(
			// Rs. 450.00: 120 + 192 + 45 + 42 + 33 + 18
			dish("Kottu", "Chicken Kottu", "1200", 10, "Godamba roti", 3, "Chicken", 120, "Eggs", 1, "Mixed vegetables", 105,
					"Curry gravy", 110, "Coconut oil", 20),
			dish("Kottu", "Cheese Kottu", "1650", 4, "Godamba roti", 3, "Chicken", 120, "Eggs", 1, "Mixed vegetables", 100,
					"Curry gravy", 110, "Coconut oil", 20, "Cheese", 60),
			dish("Kottu", "Egg Kottu", "950", 3, "Godamba roti", 3, "Eggs", 2, "Mixed vegetables", 120, "Curry gravy", 110,
					"Coconut oil", 20),
			dish("Fried Rice", "Chicken Fried Rice", "1150", 7, "Basmati rice", 220, "Chicken", 100, "Eggs", 1,
					"Mixed vegetables", 80, "Soy sauce", 10, "Coconut oil", 20),
			// Rs. 600.00: 107 + 280 + 110 + 45 + 32 + 8 + 18
			dish("Fried Rice", "Seafood Fried Rice", "1500", 5, "Basmati rice", 214, "Prawns", 100, "Cuttlefish", 50, "Eggs", 1,
					"Mixed vegetables", 80, "Soy sauce", 10, "Coconut oil", 20),
			dish("Fried Rice", "Vegetable Fried Rice", "850", 3, "Basmati rice", 220, "Mixed vegetables", 150, "Soy sauce", 10,
					"Coconut oil", 20),
			dish("Noodles", "Chicken Noodles", "1100", 4, "Egg noodles", 200, "Chicken", 100, "Mixed vegetables", 90,
					"Soy sauce", 10, "Coconut oil", 20),
			dish("Rice and Curry", "Rice and Chicken Curry", "850", 6, "Basmati rice", 200, "Chicken", 120, "Dhal", 40,
					"Coconut milk", 100, "Mixed vegetables", 80, "Coconut oil", 10),
			dish("Rice and Curry", "Rice and Fish Curry", "900", 4, "Basmati rice", 200, "Tuna", 110, "Dhal", 40,
					"Coconut milk", 100, "Mixed vegetables", 80, "Coconut oil", 10),
			dish("Short Eats", "Fish Cutlet", "160", 5, "Tuna", 25, "Potatoes", 40, "Wheat flour", 15, "Coconut oil", 8),
			dish("Short Eats", "Egg Roll", "220", 4, "Eggs", 1, "Potatoes", 30, "Wheat flour", 40, "Coconut oil", 8),
			dish("Drinks", "Plain Tea", "120", 5, "Tea leaves", 3, "Sugar", 10),
			dish("Drinks", "Milk Tea", "220", 7, "Tea leaves", 4, "Milk powder", 18, "Sugar", 12),
			dish("Drinks", "Fresh Lime Juice", "380", 4, "Limes", 2, "Sugar", 25),
			dish("Drinks", "Ginger Beer", "300", 4, "Ginger beer bottles", 1),
			dish("Drinks", "Bottled Water", "150", 4, "Water bottles", 1));

	/** @param recipe ingredient names, each followed by its quantity */
	private static Dish dish(String category, String name, String price, int popularity, Object... recipe) {
		Map<String, Integer> quantities = new LinkedHashMap<>();
		for (int i = 0; i < recipe.length; i += 2) {
			quantities.put((String) recipe[i], (Integer) recipe[i + 1]);
		}
		return new Dish(category, name, price, popularity, quantities);
	}

}
