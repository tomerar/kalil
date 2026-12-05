plugins {
    `kotlin-dsl`
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

val skillMd = rootDir.resolve("../../skills/kalil-meal/SKILL.md")
val foodBank = rootDir.resolve("../../data/food-bank")
val opsDir = rootDir.resolve("../../ops")
val appDir = rootDir.resolve("../app")

tasks.test {
    // The golden test reads the real skill (the single source, D-60) next to the reviewed golden file.
    systemProperty("kalil.skillMd", skillMd.canonicalPath)
    inputs.file(skillMd)
    // 006 T500 (A-17): the bank generator's tests read the real bank (outside android/, a declared input).
    systemProperty("kalil.foodBankDir", foodBank.canonicalPath)
    inputs.dir(foodBank)
    // T596 M2: the two public Claude review docs (the app links claude-scheduled-task.md) carry no owner text.
    systemProperty("kalil.opsDir", opsDir.canonicalPath)
    inputs.file(opsDir.resolve("claude-scheduled-task.md"))
    inputs.file(opsDir.resolve("claude-review-prompt.md"))
    // F1-39: the signing guard's test reads the committed alpha key and the app build script.
    systemProperty("kalil.appDir", appDir.canonicalPath)
    inputs.file(appDir.resolve("alpha-debug.keystore"))
    inputs.file(appDir.resolve("build.gradle.kts"))
}
