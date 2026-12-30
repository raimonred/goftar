package ir.ammar.goftar

fun expect(name: String, actual: String, wanted: String) {
    if (actual != wanted) throw AssertionError("FAILED: $name\n  got:  $actual\n  want: $wanted")
    println("ok: $name")
}

fun main() {
    expect("million combo", FaText.polish("سه میلیون و پانصد هزار تومان"),
        "۳٬۵۰۰٬۰۰۰ تومان.")
    expect("percent", FaText.polish("پنجاه درصد تخفیف"), "۵۰٪ تخفیف.")
    expect("hundreds", FaText.polish("دویست و پنجاه هزار"), "۲۵۰٬۰۰۰.")
    expect("billion", FaText.polish("دو میلیارد و سیصد میلیون"), "۲٬۳۰۰٬۰۰۰٬۰۰۰.")
    expect("single one kept", FaText.polish("یک روز خوب بود"), "یک روز خوب بود.")
    expect("question", FaText.polish("چرا دیر آمدی"), "چرا دیر آمدی؟")
    expect("comma vali", FaText.polish("می‌خواستم بیایم ولی نشد"),
        "می‌خواستم بیایم، ولی نشد.")
    expect("already punctuated", FaText.polish("سلام دنیا."), "سلام دنیا.")
    expect("cue no period", FaText.polish("بیست و پنج هزار", sentenceEnd = false), "۲۵٬۰۰۰")

    val words = listOf(
        Word("سلام", 1000, 1400), Word("دنیا", 1500, 1900),
        Word("خوبی؟", 3000, 3400)
    )
    val srt = Srt.build(words, fa = true)
    if (!srt.contains("00:00:01,000 --> 00:00:01,900")) throw AssertionError("srt timing: $srt")
    if (!srt.contains("00:00:03,000 --> 00:00:03,400")) throw AssertionError("srt gap cue: $srt")
    println("ok: srt cues")
    println("ALL TEXT TESTS PASSED")
}
