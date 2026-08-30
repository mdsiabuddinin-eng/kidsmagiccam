package com.example.model

enum class FilterType(
    val id: String,
    val title: String,
    val emoji: String,
    val badgeColor: Long,
    val isFullScreenEffect: Boolean = false
) {
    NONE(
        id = "none",
        title = "Natural",
        emoji = "✨",
        badgeColor = 0xFF94A3B8
    ),
    ASTRONAUT(
        id = "astronaut",
        title = "Astronaut",
        emoji = "🚀",
        badgeColor = 0xFF0284C7
    ),
    UNICORN(
        id = "unicorn",
        title = "Magic Unicorn",
        emoji = "🦄",
        badgeColor = 0xFFD946EF
    ),
    PANDA(
        id = "panda",
        title = "Cute Panda",
        emoji = "🐼",
        badgeColor = 0xFF475569
    ),
    ROBOT(
        id = "robot",
        title = "Funky Robot",
        emoji = "🤖",
        badgeColor = 0xFF0D9488
    ),
    WIZARD(
        id = "wizard",
        title = "Magic Wizard",
        emoji = "🧙",
        badgeColor = 0xFF8B5CF6
    ),
    FLOWER_FAIRY(
        id = "flower_fairy",
        title = "Garden Fairy",
        emoji = "🌸",
        badgeColor = 0xFF10B981
    ),
    PRINCESS(
        id = "princess",
        title = "Princess",
        emoji = "💎",
        badgeColor = 0xFFEC4899
    ),
    PUPPY(
        id = "puppy",
        title = "Happy Puppy",
        emoji = "🐶",
        badgeColor = 0xFFF59E0B
    ),
    FOOD_PARTY(
        id = "food_party",
        title = "Yummy Treats",
        emoji = "🍕",
        badgeColor = 0xFFFB923C
    ),
    RAIN_CLOUD(
        id = "rain_cloud",
        title = "Rain Cloud",
        emoji = "🌧️",
        badgeColor = 0xFF64748B
    ),
    SUNGLASSES(
        id = "sunglasses",
        title = "Cool Shades",
        emoji = "🕶️",
        badgeColor = 0xFF6366F1
    ),
    GLAM(
        id = "glam",
        title = "Kids Glam",
        emoji = "💄",
        badgeColor = 0xFFEC4899
    ),
    CROWN(
        id = "crown",
        title = "Royal Crown",
        emoji = "👑",
        badgeColor = 0xFFEAB308
    ),
    BUNNY(
        id = "bunny",
        title = "Bunny Ears",
        emoji = "🐰",
        badgeColor = 0xFFF472B6
    ),
    PARTY_HAT(
        id = "party_hat",
        title = "Party Hat",
        emoji = "🥳",
        badgeColor = 0xFF06B6D4
    ),
    SUPERHERO(
        id = "superhero",
        title = "Superhero",
        emoji = "🦸",
        badgeColor = 0xFFEF4444
    ),
    TIGER(
        id = "tiger",
        title = "Tiger Cub",
        emoji = "🐯",
        badgeColor = 0xFFF97316
    ),
    ALIEN(
        id = "alien",
        title = "Alien",
        emoji = "👽",
        badgeColor = 0xFF22C55E
    ),
    CLOWN(
        id = "clown",
        title = "Silly Clown",
        emoji = "🤡",
        badgeColor = 0xFFDC2626
    ),
    KITTY(
        id = "kitty",
        title = "Cute Kitty",
        emoji = "🎀",
        badgeColor = 0xFFF43F5E
    ),
    STAR_HEART_SHADES(
        id = "star_heart_shades",
        title = "Party Goggles",
        emoji = "💖",
        badgeColor = 0xFFA855F7
    ),
    DISGUISE(
        id = "disguise",
        title = "Mustache & Brows",
        emoji = "🥸",
        badgeColor = 0xFF78350F
    ),
    TWINKLE_STARS(
        id = "twinkle_stars",
        title = "Star Magic",
        emoji = "⭐",
        badgeColor = 0xFFFBBF24,
        isFullScreenEffect = true
    ),
    BUBBLES(
        id = "bubbles",
        title = "Soap Bubbles",
        emoji = "🫧",
        badgeColor = 0xFF38BDF8,
        isFullScreenEffect = true
    )
}
