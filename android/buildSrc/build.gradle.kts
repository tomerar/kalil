plugins {
    `kotlin-dsl`
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

val skillMd = rootDir.resolve("../../skills/kalil-meal/SKILL.md")

tasks.test {
    // The golden test reads the real skill (the single source, D-60) next to the reviewed golden file.
    systemProperty("kalil.skillMd", skillMd.canonicalPath)
    inputs.file(skillMd)
}
