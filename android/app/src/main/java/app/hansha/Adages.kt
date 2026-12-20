package app.hansha

/** Traditional proverbs plus a small offline set, so the widget shows something before the first sync. */
object Adages {

    private fun a(text: String, origin: String) = Reflection(Kind.ADAGE, text, origin)

    val ALL = listOf(
        a("However long the night, the dawn will break.", "African proverb"),
        a("If you want to go fast, go alone. If you want to go far, go together.", "African proverb"),
        a("A tree is known by its fruit.", "Proverb"),
        a("Patience is the key to contentment.", "Arabic proverb"),
        a("Trust in God, but tie your camel.", "Arabic proverb"),
        a("The best time to plant a tree was twenty years ago. The second best time is now.", "Chinese proverb"),
        a("A journey of a thousand miles begins with a single step.", "Lao Tzu"),
        a("Fall seven times, stand up eight.", "Japanese proverb"),
        a("When the roots are deep, there is no reason to fear the wind.", "African proverb"),
        a("No matter how long the rain lasts, there will be a rainbow in the sun.", "Yoruba proverb"),
        a("The one who asks questions does not lose his way.", "African proverb"),
        a("Little by little, the bird builds its nest.", "French proverb"),
        a("A smooth sea never made a skilled sailor.", "English proverb"),
        a("He who learns, teaches.", "Ethiopian proverb"),
        a("Do not look where you fell, but where you slipped.", "African proverb"),
        a("A kind word is like a spring day.", "Russian proverb"),
        a("Still waters run deep.", "English proverb"),
        a("The heart that gives, gathers.", "Proverb"),
        a("Where there is no wood, the fire goes out.", "Proverbs 26:20"),
        a("Gratitude turns what we have into enough.", "Proverb"),
        a("Rain does not fall on one roof alone.", "Cameroonian proverb"),
        a("Knowledge is like a garden: if it is not cultivated, it cannot be harvested.", "Guinean proverb"),
        a("Even the best cooking pot will not produce food.", "African proverb"),
        a("The ear of the leader must ring with the voices of the people.", "Proverb"),
        a("Haste makes waste.", "English proverb"),
        a("A good name is better than riches.", "Proverb"),
        a("Better to light a candle than to curse the darkness.", "Proverb"),
        a("The river that forgets its source will dry up.", "Yoruba proverb"),
        a("Every day is a new beginning.", "Proverb"),
        a("A wise person speaks because they have something to say; a fool because they have to say something.", "Proverb"),
        a("The friend of a man is his tongue's keeper.", "Arabic proverb"),
        a("Do not wait to strike till the iron is hot; make it hot by striking.", "Proverb"),
        a("What you sow, you reap.", "Proverb"),
        a("Silence is also speech.", "Fulani proverb"),
        a("Character is like pregnancy; it cannot be hidden.", "Yoruba proverb"),
        a("An empty vessel makes the loudest sound.", "Proverb"),
    )

    private val OFFLINE_SCRIPTURE = listOf(
        Reflection(Kind.BIBLE, "Be still, and know that I am God.", "Psalms 46:10"),
        Reflection(Kind.BIBLE, "Come to me, all you who labor and are heavily burdened, and I will give you rest.", "Matthew 11:28"),
        Reflection(Kind.BIBLE, "The LORD is my shepherd; I shall lack nothing.", "Psalms 23:1"),
        Reflection(Kind.QURAN, "Indeed, with hardship comes ease.", "Ash-Sharh 94:6", "إِنَّ مَعَ ٱلْعُسْرِ يُسْرًۭا"),
        Reflection(Kind.QURAN, "So remember Me; I will remember you.", "Al-Baqarah 2:152", "فَٱذْكُرُونِىٓ أَذْكُرْكُمْ"),
        Reflection(Kind.QURAN, "And He is with you wherever you are.", "Al-Hadid 57:4", "وَهُوَ مَعَكُمْ أَيْنَ مَا كُنتُمْ"),
        Reflection(Kind.QUOTE, "In the depth of winter, I finally learned that there was within me an invincible summer.", "Albert Camus"),
        Reflection(Kind.QUOTE, "What we think, we become.", "Buddha"),
    )

    fun offline(kinds: Set<Kind>): List<Reflection> =
        (OFFLINE_SCRIPTURE + ALL).filter { it.kind in kinds } // fixed order, so app and card agree
}
