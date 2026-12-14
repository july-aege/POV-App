// ============================================================================
//  eslint.config.js  –  Prüfregeln für den Code (npm run lint)
// ============================================================================
//
//  ESLint liest den Code, ohne ihn auszuführen, und meldet wahrscheinliche Fehler
//  (z. B. unbenutzte Variablen, falsche Namen, Fehler im Vue-Template).
//  Es ändert nichts am Code.
//
//  Logikordner (lib, services, stores, data): Diese Dateien werden nicht von Hand
//  «verbessert». Dort sind alle Meldungen nur Warnungen, damit «npm run lint»
//  trotzdem ohne Fehler durchläuft.
// ============================================================================

import js from '@eslint/js'
import pluginVue from 'eslint-plugin-vue'
import ohneFormatRegeln from 'eslint-config-prettier/flat'
import globals from 'globals'

const LOGIK = ['src/lib/**', 'src/services/**', 'src/stores/**', 'src/data/**']

/** Gleiche Regeln wie «recommended», aber jede eingeschaltete Regel nur als Warnung. */
function nurWarnungen(regeln) {
  return Object.fromEntries(
    Object.entries(regeln)
      .filter(([, wert]) => (Array.isArray(wert) ? wert[0] : wert) !== 'off')
      .map(([name, wert]) => [name, Array.isArray(wert) ? ['warn', ...wert.slice(1)] : 'warn'])
  )
}

export default [
  { ignores: ['dist/**', 'node_modules/**'] },

  js.configs.recommended,
  ...pluginVue.configs['flat/recommended'],

  {
    files: ['src/**/*.{js,vue}'],
    languageOptions: { ecmaVersion: 'latest', sourceType: 'module', globals: { ...globals.browser } }
  },
  {
    files: ['*.config.js', 'tests/**/*.js'],
    languageOptions: { ecmaVersion: 'latest', sourceType: 'module', globals: { ...globals.node } }
  },

  { files: LOGIK, rules: nurWarnungen(js.configs.recommended.rules) },

  // Formatierung macht Prettier: Regeln, die sich mit Prettier beissen, ausschalten
  ohneFormatRegeln
]
