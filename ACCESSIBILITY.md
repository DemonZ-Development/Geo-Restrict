# Accessibility Statement

GeoRestrict maintains documentation and configuration guides aimed at being readable and usable across desktop browsers, mobile screens, keyboards, and assistive technology.

## Measures Taken

- Semantic HTML landmarks, headings, labels, and button controls across the documentation site in `docs/`
- Keyboard-operable navigation drawer, `Escape` dismissal, and focus-visible outlines
- Dark and light color schemes following system preferences with WCAG AA text contrast
- Respect for `prefers-reduced-motion`, switching animated banners and icons to static PNGs and disabling decorative animations
- Support for `forced-colors` (high-contrast) mode and clean print styles
- Accessible FAQ accordion buttons using `aria-expanded` and `aria-controls`

## Supported Environments

The documentation site is built for current versions of Chrome, Firefox, Edge, and Safari on desktop and mobile, with standard screen readers and keyboard navigation.

## Known Limitations

- Code blocks require horizontal scrolling on narrow viewports.
- Some third-party embeds or badges linked externally (such as bStats pages and GitHub issues) are governed by their own accessibility practices.
- Terminal/in-game Minecraft formatting codes depend on each server platform and client accessibility setting.

## Feedback

If you run into an accessibility barrier in the documentation site, README, or in-game command messages, email [demonzdevelopment@gmail.com](mailto:demonzdevelopment@gmail.com) or open an issue on [GitHub](https://github.com/DemonZ-Development/Geo-Restrict/issues). Include the page URL or command, your browser or assistive tool, and what got in the way so we can fix it.
