package com.superbazaar.admin.data

object CategoryConstants {
    val MAIN_CATEGORIES = listOf(
        "✨ For You",
        "Fashion & Apparel",
        "Electronics & Gadgets",
        "Home & Kitchen",
        "Groceries & Essentials",
        "Beauty & Personal Care",
        "Health & Wellness",
        "Sports & Fitness",
        "Toys & Games",
        "Books & Stationery",
        "Automotive Parts",
        "Jewelry & Accessories",
        "Furniture & Decor"
    )

    val SUB_CATEGORY_MATRIX = mapOf(
        "Fashion & Apparel" to listOf("Men's Wear", "Women's Wear", "Footwear", "Kids Clothing", "Activewear", "Traditional Attire"),
        "Electronics & Gadgets" to listOf("Smartphones", "Laptops & Computers", "Audio Devices", "Wearables", "Cameras", "PC Gaming Accessories"),
        "Home & Kitchen" to listOf("Cookware", "Home Decor", "Small Appliances", "Bedding & Bath", "Smart Home Devices"),
        "Groceries & Essentials" to listOf("Snacks & Beverages", "Dairy & Eggs", "Staples & Grains", "Household Supplies", "Packaged Foods"),
        "Beauty & Personal Care" to listOf("Cosmetics", "Skincare", "Haircare", "Fragrances", "Personal Grooming Kits"),
        "Health & Wellness" to listOf("Supplements", "Medical Supplies", "Fitness Equipment", "Personal Care Appliances"),
        "Sports & Fitness" to listOf("Outdoor Gear", "Gym Equipment", "Sports Apparel", "Team Sports Gear Accessories"),
        "Toys & Games" to listOf("Board Games", "Action Figures", "Educational Toys", "RC Cars & Drones", "Puzzles"),
        "Books & Stationery" to listOf("Educational Books", "Office Stationery", "Fiction & Novels", "Art Supplies", "Journals"),
        "Automotive Parts" to listOf("Car Accessories", "Engine Oil & Fluids", "Motorcycle Gear", "Tools & Hardware Specialties"),
        "Jewelry & Accessories" to listOf("Fine Jewelry", "Sunglasses", "Watches", "Handbags & Wallets", "Travel Luggage"),
        "Furniture & Decor" to listOf("Living Room Furniture", "Bedroom Furniture", "Office Furniture", "Wall Art & Frames", "Lighting Fixtures")
    )
}
