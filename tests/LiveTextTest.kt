package ir.ammar.goftar

fun check(name: String, cond: Boolean) {
    if (!cond) throw AssertionError("FAILED: $name")
    println("ok: $name")
}

fun main() {
    val live = LiveText()
    live.feed("""[{"type":"partial","open":[{"text":"سلام","start":0.1,"end":0.4}],"tail":[{"text":"دنیا","start":0.5,"end":0.8}]}]""")
    check("partial shows", live.fullText() == "سلام دنیا")
    live.feed("""[{"type":"commit","words":[{"text":"سلام","start":0.1,"end":0.4},{"text":"دنیا،","start":0.5,"end":0.8}]},{"type":"partial","open":[{"text":"خوبی؟","start":1.0,"end":1.3}],"tail":[]}]""")
    check("commit+partial", live.fullText() == "سلام دنیا، خوبی؟")
    live.feed("""[{"type":"eou","at":1.4,"p":0.93}]""")
    check("eou ignored", live.fullText() == "سلام دنیا، خوبی؟")
    live.feed("""[{"type":"replace","words":[{"text":"سلام","start":0.1,"end":0.4},{"text":"دنیا.","start":0.5,"end":0.9}]}]""")
    check("replace committed", live.committedText() == "سلام دنیا.")
    val words = parseWordsJson("""[{"text":"Hello,","start":0.52,"end":0.9},{"text":"world","start":1.0,"end":1.4}]""")
    check("file words parse", words.size == 2 && words[0].startMs == 520L && words[1].text == "world")
    check("join punctuation", LiveText.joinWords(listOf("سلام", "،", "خوبی", "؟")) == "سلام، خوبی؟")
    println("ALL TESTS PASSED")
}
