package org.rsmod.content.generic.items.pack

import dev.openrune.definition.dbtables.DBTableBuilder

/** The two recipe books of the gnome restaurant: a list of recipes, then two pages for each. */
internal object GnomeRecipeBooks {
    private const val LINE_BREAK = "<br>"
    private const val PICTURE_LINES = 7

    private class Recipe(
        val title: String,
        val picture: String,
        val left: List<String>,
        val right: List<String>,
    )

    fun DBTableBuilder.gnomeRecipeBooks() {
        book(
            row = "dbrow.giannes_cook_book",
            title = "Gianne's Cook Book",
            contents =
                listOf(
                    listOf(
                        heading("Gnome Bowls"),
                        "",
                        "Chocolate Bomb",
                        "Tangled Toad's Legs",
                        "Worm Hole",
                        "Veg Ball",
                        "",
                        heading("Gnome Crunchies"),
                        "",
                        "Worm Crunchies",
                        "Choc Chip Crunchies",
                        "Spicy Crunchies",
                        "Toad Crunchies",
                    ),
                    listOf(
                        heading("Gnome Battas"),
                        "",
                        "Worm Batta",
                        "Toad Batta",
                        "Cheese & Tomato Batta",
                        "Fruit Batta",
                        "Vegetable Batta",
                    ),
                ),
            recipes = dishes,
        )
        book(
            row = "dbrow.blurberry_cocktail_guide",
            title = "The Blurberry Cocktail Guide",
            contents =
                listOf(
                    emptyList(),
                    listOf(
                        "",
                        heading("Cocktail Recipes"),
                        "",
                        "",
                        "Blurberry Special",
                        "Chocolate Saturday",
                        "Drunk Dragon",
                        "Fruit Blast",
                        "Pineapple Punch",
                        "Short Green Guy",
                        "Wizard Blizzard",
                    ),
                ),
            recipes = cocktails,
        )
    }

    private val dishes =
        listOf(
            dish(
                "Chocolate Bomb",
                "obj.chocolate_bomb",
                left =
                    listOf(
                        "Knead a ball of Gianne",
                        "dough into a gnomebowl",
                        "mould. Bake this briefly.",
                        "Decadently add four bars of",
                        "chocolate to the bowl and top",
                        "with one sprig of equa leaves.",
                        "Bake the bowl in the oven to",
                    ),
                right =
                    listOf(
                        "melt the chocolate. Then mix",
                        "in two big dollops of cream",
                        "and finally sprinkle chocolate",
                        "dust all over.",
                    ),
                trivia =
                    listOf(
                        "Chocolate is a relatively",
                        "recent cooking ingredients",
                        "for gnomes, having been",
                        "imported from human lands.",
                    ),
            ),
            dish(
                "Tangled Toad's Legs",
                "obj.tangled_toads_legs",
                left =
                    listOf(
                        "Shape a portion of fresh",
                        "Gianne dough into a",
                        "gnomebowl mould. Bake this",
                        "until it is slightly springy.",
                        "Add to the bowl... 4 pairs of",
                        "toad's legs 2 portions of",
                        "cheese 2 sprigs of equa",
                    ),
                right =
                    listOf(
                        "leaves 2 dashes of gnome",
                        "spice 1 bunch of dwellberries",
                        "Bake the dish in the oven",
                        "once more prior to serving.",
                    ),
                trivia =
                    listOf(
                        "Tangled Toads Legs was a",
                        "special dish created by gnome",
                        "chef Deelie to celebrate the",
                        "first Healthorg the Great",
                        "Day.",
                    ),
            ),
            dish(
                "Worm Hole",
                "obj.worm_hole",
                left =
                    listOf(
                        "Starting with a gnomebowl",
                        "mould, shape a portion of",
                        "fresh Gianne dough into a",
                        "rough bowl. Bake this until it",
                        "is firm to the touch. Add to",
                        "the bowl four king worms,",
                        "two onions and a dash of",
                    ),
                right =
                    listOf(
                        "gnome spices. Bake the bowl",
                        "in the oven once more. To",
                        "finish the dish simply add a",
                        "topping of equa leaves.",
                    ),
                trivia =
                    listOf(
                        "Worms are specially favoured",
                        "by gnomes as they",
                        "purportedly aid virility.",
                    ),
            ),
            dish(
                "Veg Ball",
                "obj.veg_ball",
                left =
                    listOf(
                        "As with all gnomebowl dishes,",
                        "throw a ball of fresh Gianne",
                        "dough into a mould. Bake",
                        "this as usual. Bake this",
                        "briefly. Add to the bowl two",
                        "onions, two potatoes and a",
                        "dash of gnome spices. Bake",
                    ),
                right =
                    listOf(
                        "the bowl in the oven once",
                        "more. To finish simply top",
                        "with equa leaves.",
                    ),
                trivia =
                    listOf(
                        "Vegetable dishes are seen as",
                        "luxurious food, since for most",
                        "of gnome history growing",
                        "vegetables was harder than",
                        "finding toads and worms",
                    ),
            ),
            dish(
                "Worm Crunchies",
                "obj.worm_crunchies",
                left =
                    listOf(
                        "Using a crunchy tray, form",
                        "a portion of Gianne dough",
                        "into small evenly sized balls.",
                        "Heat these briefly in an",
                        "oven. Mix into the dough",
                        "balls two king worms, one",
                        "sprig of equa leaves and a",
                    ),
                right =
                    listOf(
                        "shake of gnome spices. Bake",
                        "the crunchies for a short",
                        "time in the oven. Sprinkle",
                        "generously with gnome spices",
                        "to finish.",
                    ),
                trivia =
                    listOf(
                        "Crunchies were invented",
                        "accidentally by Pukkamay,",
                        "who was Deelie's assistant",
                        "before his sacking. He started",
                        "a successful crunchy making",
                        "business before dying in a",
                        "bizarre Terrorbird accident.",
                    ),
            ),
            dish(
                "Choc Chip Crunchies",
                "obj.chocchip_crunchies",
                left =
                    listOf(
                        "Fill up a crunchy tray with",
                        "balls of Gianne dough. Heat",
                        "these briefly in a warm oven.",
                        "Break up two bars of",
                        "chocolate and mix these with",
                        "the balls of dough. Next add",
                        "a little gnome spice to each",
                    ),
                right =
                    listOf(
                        "ball. Bake the crunchies for a",
                        "short time in the oven. Top",
                        "the crunchies with a",
                        "sprinkling of chocolate dust to",
                        "finish.",
                    ),
                trivia =
                    listOf(
                        "(A large chocolate stain",
                        "covers the rest of the page.)",
                    ),
            ),
            dish(
                "Spicy Crunchies",
                "obj.spicy_crunchies",
                left =
                    listOf(
                        "Using a crunchy tray, form",
                        "a portion of Gianne dough",
                        "into small evenly sized balls.",
                        "Heat these briefly in a warm",
                        "oven. Add a generous shake",
                        "of spice and two sprigs of",
                        "equa leaves to the dough",
                    ),
                right =
                    listOf(
                        "balls. Bake the crunchies for",
                        "a short time in the oven.",
                        "Sprinkle a load more gnome",
                        "spice over the cookies to",
                        "finish.",
                    ),
                trivia =
                    listOf(
                        "The special mix of herbs and",
                        "spices in gnome spice is a",
                        "closely guarded secret. It is",
                        "rumoured to contain (the",
                        "rest is scribbled out)",
                    ),
            ),
            dish(
                "Toad Crunchies",
                "obj.toad_crunchies",
                left =
                    listOf(
                        "Fill a crunchy tray with",
                        "Gianne dough as normal.",
                        "Heat these briefly in a warm",
                        "oven. Mix into the dough",
                        "balls two pairs of toad's legs",
                        "and a shake of gnome spices.",
                        "Bake the crunchies for a",
                    ),
                right =
                    listOf(
                        "short time in the oven. Finish",
                        "the crunchies with a",
                        "sprinkling of equa leaves.",
                    ),
                trivia =
                    listOf(
                        "When Pukkamay first made",
                        "toad crunchies, everyone",
                        "thought he was mad. 'Chewy",
                        "toads, in crunchies? It'll",
                        "never work' they said - how",
                        "wrong they were...",
                    ),
            ),
            dish(
                "Worm Batta",
                "obj.worm_batta",
                left =
                    listOf(
                        "First take some fresh Gianne",
                        "dough and place it in a batta",
                        "tin. Bake the dough until it is",
                        "lightly browned. Take one",
                        "king worm, some gnome spice",
                        "and a little cheese. Add these",
                        "to the batta before briefly",
                    ),
                right =
                    listOf(
                        "baking it in the oven once",
                        "more. Finish the batta with a",
                        "topping of equa leaves.",
                    ),
                trivia =
                    listOf(
                        "Battas are usually cooked by",
                        "gnome mother during the",
                        "cold winter months.",
                    ),
            ),
            dish(
                "Toad Batta",
                "obj.toad_batta",
                left =
                    listOf(
                        "Mould some Gianne dough",
                        "into a batta tin. Bake the tin",
                        "until it is almost cooked.",
                        "Next add some prime toad's",
                        "legs, a sprig of equa leaves",
                        "and some spice along with",
                        "some cheese to the batta.",
                    ),
                right =
                    listOf(
                        "Bake the batta in the oven",
                        "once more and serve hot.",
                    ),
                trivia =
                    listOf(
                        "Toad battas are sometimes",
                        "called Toad in the Hole.",
                        "Apparently there is a similar",
                        "human dish that uses",
                        "sausages. How odd.",
                    ),
            ),
            dish(
                "Cheese & Tomato Batta",
                "obj.cheese+tom_batta",
                left =
                    listOf(
                        "Place some Gianne dough in",
                        "a batta tin. Bake it as",
                        "normal. Top the plain batta",
                        "with equal quantities of cheese",
                        "and tomato. Place the batta",
                        "in the oven once more until",
                        "all the cheese has melted.",
                    ),
                right =
                    listOf(
                        "Finish the dish with a",
                        "sprinkling of equa leaves.",
                    ),
                trivia =
                    listOf(
                        "The combination of cheese",
                        "and tomato was discovered",
                        "by the explorer Wingstone",
                        "while was visiting the human",
                        "lands. Apparently it's used a",
                        "lot in a strange flat human",
                        "dish called a pizza.",
                    ),
            ),
            // UNVERIFIED: where the lines of the last two recipes break.
            dish(
                "Fruit Batta",
                "obj.fruit_batta",
                left =
                    listOf(
                        "Prepare Gianne dough in a",
                        "batta tin as normal. Bake the",
                        "dough for a short while. Top",
                        "the batta with chunks of",
                        "pineapple, orange and lime.",
                        "Lay four sprigs of equa",
                        "leaves on top of the batta",
                    ),
                right =
                    listOf(
                        "before baking it in the oven",
                        "once more. Finish the batta",
                        "with a sprinkling of gnome",
                        "spices.",
                    ),
                trivia =
                    listOf(
                        "Battas are normally savoury",
                        "dish, and the fruit batta is",
                        "definitely an acquired taste.",
                    ),
            ),
            dish(
                "Vegetable Batta",
                "obj.vegetable_batta",
                left =
                    listOf(
                        "Place some Gianne dough in",
                        "a batta tin and bake as",
                        "normal. Add to the plain",
                        "batta two tomatos, one onion,",
                        "one cabbage and some",
                        "dwellberries. Top the batta",
                        "with cheese and briefly place",
                    ),
                right =
                    listOf(
                        "it in the oven once more.",
                        "Finish the dish with a",
                        "sprinkling of equa leaves.",
                    ),
                trivia =
                    listOf(
                        "There's no better batta than",
                        "a vegetable batta.",
                    ),
            ),
        )

    private val mix =
        listOf(
            "Mix the ingredients together",
            "in the cocktail shaker. Shake",
            "well and pour into a glass.",
        )

    private val cocktails =
        listOf(
            cocktail(
                "Blurberry Special",
                "obj.blurberry_special",
                ingredients =
                    listOf(
                        "1 shot vodka",
                        "1 shot gin",
                        "1 shot brandy",
                        "Juice 2 lemons",
                        "Juice 1 orange",
                    ),
                method =
                    mix +
                        listOf(
                            "Add diced orange followed by",
                            "chunks of lemon. Top the",
                            "glass with a slice of lime and",
                            "finish with some equa leaves.",
                        ),
            ),
            cocktail(
                "Chocolate Saturday",
                "obj.chocolate_saturday",
                ingredients =
                    listOf(
                        "1 shot whisky",
                        "1 sprig of equa leaves",
                        "Dash of milk",
                        "1 bar of chocolate",
                    ),
                method =
                    listOf(
                        "Mix the ingredients together",
                        "in the cocktail shaker along",
                        "with a crumbled chocolate",
                        "bar. Shake well and pour into",
                        "a glass. Warm it in an oven,",
                        "then add fresh cream. Finally",
                        "sprinkle with chocolate dust.",
                    ),
            ),
            cocktail(
                "Drunk Dragon",
                "obj.drunk_dragon",
                ingredients = listOf("1 shot vodka", "1 shot gin", "Dwellberry juice"),
                method =
                    mix +
                        listOf(
                            "Add diced pineapple then top",
                            "with fresh cream.",
                            "Heat the drink briefly in a",
                            "warm oven before serving.",
                        ),
            ),
            cocktail(
                "Fruit Blast",
                "obj.fruit_blast",
                ingredients = listOf("Juice 1 pineapple", "Juice 1 orange", "Juice 1 lemon"),
                method =
                    mix +
                        listOf(
                            "Simply top with slices of fresh",
                            "lemon to finish this light and",
                            "refreshing mix.",
                        ),
            ),
            cocktail(
                "Pineapple Punch",
                "obj.pineapple_punch",
                ingredients = listOf("Juice 1 lemon", "Juice 1 orange", "Juice 2 pineapples"),
                method =
                    mix +
                        listOf(
                            "Add chunks of pineapple",
                            "followed by diced lime.",
                            "Finish the drink by placing a",
                            "single slice of orange on top.",
                        ),
            ),
            cocktail(
                "Short Green Guy (SGG)",
                "obj.sgg",
                ingredients = listOf("1 shot vodka", "Juice 3 limes"),
                method =
                    mix +
                        listOf(
                            "Add a sprinkling of equa",
                            "leaves followed by a single",
                            "lime slice to finish this gnome",
                            "classic.",
                        ),
            ),
            cocktail(
                "Wizard Blizzard",
                "obj.wizard_blizzard",
                ingredients =
                    listOf(
                        "2 shots vodka",
                        "1 shot gin",
                        "Juice 1 orange",
                        "Juice 1 lime",
                        "Juice 1 lemon",
                    ),
                method =
                    mix +
                        listOf(
                            "Add pineapple chunks to the",
                            "drink.",
                            "Finally finish this magical",
                            "concoction with slices of lime.",
                        ),
            ),
        )

    private fun dish(
        title: String,
        picture: String,
        left: List<String>,
        right: List<String>,
        trivia: List<String>,
    ) = Recipe(title, picture, blank(PICTURE_LINES) + left, right + blank(2) + trivia)

    private fun cocktail(
        title: String,
        picture: String,
        ingredients: List<String>,
        method: List<String>,
    ) =
        Recipe(
            title,
            picture,
            left = blank(PICTURE_LINES - 1) + "Ingredients:" + "" + ingredients,
            right = blank(3) + method,
        )

    private fun DBTableBuilder.book(
        row: String,
        title: String,
        contents: List<List<String>>,
        recipes: List<Recipe>,
    ) {
        val recipePages = recipes.flatMap { listOf(listOf(heading(it.title)) + it.left, it.right) }
        row(row) {
            column(BooksTable.TITLE, title)
            column(BooksTable.PAGES, *(contents + recipePages).map(::page).toTypedArray())
            columnRSCM(BooksTable.PICTURES, *recipes.map { it.picture }.toTypedArray())
        }
    }

    private fun page(lines: List<String>): String = lines.joinToString(LINE_BREAK)

    private fun heading(text: String): String = "<col=000080>$text</col>"

    private fun blank(lines: Int): List<String> = List(lines) { "" }
}
