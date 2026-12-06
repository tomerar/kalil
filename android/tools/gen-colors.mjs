// Generates Kalil's M3 color schemes with Google's material-color-utilities (the library behind
// Material Theme Builder): design-system v2 Part A §A — 5 themes × light/dark × 3 contrast levels.
// Run: (cd android/tools && npm install && npm run gen-colors). Output is committed:
//   app/src/main/kotlin/app/kalil/ui/theme/Color.kt          (Kalil standard light/dark — v1 names)
//   app/src/main/kotlin/app/kalil/ui/theme/KalilSchemes.kt   (all themes × modes × contrast)
import { writeFileSync } from 'node:fs';
import {
  argbFromHex, hexFromArgb, Hct, TonalPalette, DynamicScheme, MaterialDynamicColors,
  SchemeTonalSpot, SchemeMonochrome,
} from '@material/material-color-utilities';

// Variant.TONAL_SPOT (enum value from scheme/variant.js, not exported by the package index).
const VARIANT_TONAL_SPOT = 2;
const CONTRASTS = { STANDARD: 0, MEDIUM: 0.5, HIGH: 1 };

// 013 FR-B06 / design-system §Q (D-99, D-100, P16 calm brand, colourful data): the default Kalil theme takes the brand.
// Ink is primary on cream, mint only for containers and accents (never text on cream); dark: night surface, mint primary.
const BRAND = { ink: '#0F3B30', cream: '#F4EFE3', mint: '#9BE3C3', night: '#0B1714' };

// design-system v2 §A. Kalil keeps its v1 secondary/tertiary seeds; the others are tonal-spot schemes.
const THEMES = {
  KALIL: {
    seed: BRAND.ink, secondary: '#5B6B63', tertiary: '#E08A3C', light: BRAND.cream, dark: BRAND.night,
    // Neutrals follow each mode's surface (warm cream by day, green night), so cards and sheets match it.
    neutral: { light: BRAND.cream, dark: BRAND.night },
    // Every contrast level keeps the brand surfaces and the ink (light) primary; the exact brand pairs below are the
    // standard level's — medium/high keep their generated, stronger pairs (ThemeQualityTest holds them ≥ standard).
    brand: {
      all: { light: { primary: BRAND.ink, surfaceTint: BRAND.ink }, dark: {} },
      standard: {
        light: { onPrimary: BRAND.cream, primaryContainer: BRAND.mint, onPrimaryContainer: BRAND.ink, inversePrimary: BRAND.mint },
        dark: { primary: BRAND.mint, onPrimary: BRAND.ink, surfaceTint: BRAND.mint, inversePrimary: BRAND.ink },
      },
    },
  },
  FOREST: { seed: '#4F6B2A', light: '#F6F8F2', dark: '#12160E' },
  OCEAN: { seed: '#0E6E68', light: '#F4F9F9', dark: '#0E1717' },
  SUNSET: { seed: '#8E3B6A', light: '#FBF6F9', dark: '#171015' },
  MONO: { seed: '#4A4F55', light: '#F6F7F8', dark: '#121417', mono: true },
};

const ROLES = [
  'primary', 'onPrimary', 'primaryContainer', 'onPrimaryContainer', 'inversePrimary',
  'secondary', 'onSecondary', 'secondaryContainer', 'onSecondaryContainer',
  'tertiary', 'onTertiary', 'tertiaryContainer', 'onTertiaryContainer',
  'background', 'onBackground', 'surface', 'onSurface', 'surfaceVariant', 'onSurfaceVariant',
  'surfaceTint', 'inverseSurface', 'inverseOnSurface',
  'error', 'onError', 'errorContainer', 'onErrorContainer',
  'outline', 'outlineVariant', 'scrim',
  'surfaceBright', 'surfaceContainer', 'surfaceContainerHigh', 'surfaceContainerHighest',
  'surfaceContainerLow', 'surfaceContainerLowest', 'surfaceDim',
];

function dynamic(t, isDark, contrastLevel) {
  const source = Hct.fromInt(argbFromHex(t.seed));
  const neutral = t.neutral ? Hct.fromInt(argbFromHex(isDark ? t.neutral.dark : t.neutral.light)) : source;
  if (t.mono) return new SchemeMonochrome(source, isDark, contrastLevel);
  if (!t.secondary) return new SchemeTonalSpot(source, isDark, contrastLevel);
  return new DynamicScheme({
    sourceColorHct: source, variant: VARIANT_TONAL_SPOT, contrastLevel, isDark,
    primaryPalette: TonalPalette.fromInt(argbFromHex(t.seed)),
    secondaryPalette: TonalPalette.fromInt(argbFromHex(t.secondary)),
    tertiaryPalette: TonalPalette.fromInt(argbFromHex(t.tertiary)),
    neutralPalette: TonalPalette.fromHueAndChroma(neutral.hue, 6),
    neutralVariantPalette: TonalPalette.fromHueAndChroma(neutral.hue, 8),
    errorPalette: TonalPalette.fromHueAndChroma(25, 84), // M3 default error
  });
}

function scheme(t, isDark, contrastLevel) {
  const s = dynamic(t, isDark, contrastLevel);
  const out = {};
  for (const role of ROLES) out[role] = hexFromArgb(MaterialDynamicColors[role].getArgb(s)).toUpperCase();
  if (t.brand) {
    // The brand theme: cream / night surfaces at every contrast level (§Q), then the brand role overrides.
    out.background = out.surface = isDark ? t.dark : t.light;
    const mode = isDark ? 'dark' : 'light';
    Object.assign(out, t.brand.all[mode], contrastLevel === 0 ? t.brand.standard[mode] : {});
  } else if (contrastLevel === 0) {
    // The approved surfaces (standard contrast only — higher contrast keeps the generated values).
    out.background = out.surface = isDark ? t.dark : t.light;
  }
  return out;
}

const kt = (name, fn, c, prefix = '', indent = '') =>
  `${indent}${prefix}val ${name} = ${fn}(\n` + ROLES.map((r) => `${indent}    ${r} = Color(0xFF${c[r].slice(1)}),`).join('\n') + `\n${indent})\n`;

const header = `// GENERATED by android/tools/gen-colors.mjs from design-system v2 Part A §A — do not edit by hand.
package app.kalil.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
`;

const brandTokens = `
/** 013 FR-B06 (design-system §Q): the brand colours. Only the default Kalil theme uses them; data colours never do. */
val BrandInk = Color(0xFF${BRAND.ink.slice(1)})
val BrandCream = Color(0xFF${BRAND.cream.slice(1)})
val BrandMint = Color(0xFF${BRAND.mint.slice(1)})
val BrandNight = Color(0xFF${BRAND.night.slice(1)})
`;

writeFileSync(new URL('../app/src/main/kotlin/app/kalil/ui/theme/Color.kt', import.meta.url),
  `${header}${brandTokens}\n${kt('KalilLightColors', 'lightColorScheme', scheme(THEMES.KALIL, false, 0))}\n${kt('KalilDarkColors', 'darkColorScheme', scheme(THEMES.KALIL, true, 0))}`);

const names = [];
let body = '';
for (const [theme, t] of Object.entries(THEMES)) {
  for (const [contrast, level] of Object.entries(CONTRASTS)) {
    for (const dark of [false, true]) {
      const name = `${theme.toLowerCase()}${dark ? 'Dark' : 'Light'}${contrast[0]}${contrast.slice(1).toLowerCase()}`;
      names.push([theme, contrast, dark, name]);
      body += '\n' + kt(name, dark ? 'darkColorScheme' : 'lightColorScheme', scheme(t, dark, level), 'private ', '    ');
    }
  }
}
const when = names.map(([th, c, d, n]) => `            Triple(KalilThemeName.${th}, KalilContrast.${c}, ${d}) -> ${n}`).join('\n');
writeFileSync(new URL('../app/src/main/kotlin/app/kalil/ui/theme/KalilSchemes.kt', import.meta.url),
  `${header.replace('import androidx.compose.material3.darkColorScheme', 'import androidx.compose.material3.ColorScheme\nimport androidx.compose.material3.darkColorScheme')}
/** Every Kalil scheme: theme × contrast × light/dark (design-system v2 §A). */
@Suppress("LargeClass", "MagicNumber", "CyclomaticComplexMethod")
object KalilSchemes {
    fun get(theme: KalilThemeName, contrast: KalilContrast, dark: Boolean): ColorScheme =
        when (Triple(theme, contrast, dark)) {
${when}
            else -> error("no scheme")
        }
${body}}
`);
console.log(`Color.kt + KalilSchemes.kt written (${names.length} schemes)`);
