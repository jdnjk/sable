- Use Java 25 and the unobfuscated Minecraft 26.3 build toolchain, with local Veil and Sable Companion composite builds.
- Move plot terrain to RenderPearl's opaque, classic transparency, and OIT passes; submit plot block entities and overlays through extracted render state.
- Migrate physics data reload listeners and forced plot chunk tickets to the 26.3 APIs.

- Fix an issue where Sable broke entities standing on fluids (like Striders)
- Tweak some Sable fabric networking mixins to hopefully fix it up a bit