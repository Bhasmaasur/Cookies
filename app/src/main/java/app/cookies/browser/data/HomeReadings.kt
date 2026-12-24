package app.cookies.browser.data

/** Short excerpts from classical Sanskrit texts, with original plain-English readings.
 * The chapter and verse stay with the passage. The data ships with signed releases.
 */
internal object HomeReadings {
    val verses = listOf(
        Quote("कर्मण्येवाधिकारस्ते मा फलेषु कदाचन ।\nमा कर्मफलहेतुर्भूर्मा ते सङ्गोऽस्त्वकर्मणि ॥",
            "Bhagavad Gita 2.47", "Give your attention to the work. You cannot claim its outcome, and uncertainty need not stop you from acting."),
        Quote("आ नो भद्राः क्रतवो यन्तु विश्वतः ।", "Rig Veda 1.89.1", "May good ideas reach us from every direction."),
        Quote("असतो मा सद्गमय ।\nतमसो मा ज्योतिर्गमय ।\nमृत्योर्मामृतं गमय ।", "Brihadaranyaka Upanishad 1.3.28",
            "Lead me from untruth to truth, from darkness to light, from death to immortality."),
        Quote("न हि ज्ञानेन सदृशं पवित्रमिह विद्यते ।", "Bhagavad Gita 4.38", "Nothing in this world purifies quite like knowledge."),
        Quote("सं गच्छध्वं सं वदध्वं सं वो मनांसि जानताम् ।", "Rig Veda 10.191.2",
            "Walk together, speak together and come to understand one another."),
        Quote("सत्यं वद । धर्मं चर । स्वाध्यायान्मा प्रमदः ।", "Taittiriya Upanishad 1.11.1",
            "Speak truthfully, do what is right and keep studying."),
        Quote("उद्धरेदात्मनात्मानं नात्मानमवसादयेत् ।\nआत्मैव ह्यात्मनो बन्धुरात्मैव रिपुरात्मनः ॥",
            "Bhagavad Gita 6.5", "Lift yourself up. Your own mind can be your friend or work against you."),
        Quote("सत्यमेव जयते नानृतम् ।", "Mundaka Upanishad 3.1.6", "Truth alone prevails over falsehood."),
    )

    val lessons = listOf(
        Quote("To find 15% of a price, add 10% and half of that. For ₹800, that’s ₹80 + ₹40 = ₹120.", "Everyday maths", lesson = true),
        Quote("A rainbow is a circle. On the ground you usually see only the arc above the horizon.", "Light", lesson = true),
        Quote("A web address is easiest to check from the right. In shop.example.org, shop is a subdomain of example.org.", "The web", lesson = true),
        Quote("Fold a square along a diagonal. The two equal triangles show why each has half the area of the square.", "Geometry", lesson = true),
        Quote("Seasons change because Earth’s axis tilts. When the north leans toward the Sun, its days grow longer.", "Astronomy", lesson = true),
        Quote("Try recalling one idea before you look back at your notes. What you miss tells you what to review next.", "Learning", lesson = true),
        Quote("A 20% rise followed by a 20% fall leaves you below the start. ₹100 becomes ₹120, then ₹96.", "Percentages", lesson = true),
        Quote("In binary, the places from right to left are 1, 2, 4, 8 and so on. The number 101 is 4 + 1, or five.", "Computing", lesson = true),
        Quote("Touch metal and wood in the same room. Metal often feels cooler because it carries heat away from your hand faster.", "Heat", lesson = true),
        Quote("Split a long list in half with each guess. You can locate one item among 1,024 sorted items with ten yes-or-no choices.", "Binary search", lesson = true),
        Quote("A litre fills a cube measuring 10 cm on each side. That’s 1,000 cubic centimetres.", "Measurement", lesson = true),
        Quote("To test divisibility by 9, add the digits. For 729, the sum is 18, so 729 divides evenly by 9.", "Number patterns", lesson = true),
        Quote("If two routes cover 60 km each at 30 and 60 km/h, the average is 40 km/h. Divide 120 km by three hours.", "Average speed", lesson = true),
        Quote("A median is the middle of a sorted list. For 2, 3, 4, 5 and 100, it’s 4 even though the mean is 22.8.", "Statistics", lesson = true),
        Quote("Sound needs matter to travel through. Light can cross empty space, which is why sunlight reaches Earth.", "Waves", lesson = true),
        Quote("A square kilometre contains a million square metres. The conversion applies to both length and width.", "Area", lesson = true),
    )
}
