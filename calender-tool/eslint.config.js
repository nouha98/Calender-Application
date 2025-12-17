import js from '@eslint/js'
import globals from 'globals'
import { globalIgnores } from 'eslint/config'

export default [
  // Base recommended rules from ESLint
  js.configs.recommended,

  // Ignore build output
  globalIgnores(['dist']),

  // Project-specific settings
  {
    files: ['**/*.js'],
    languageOptions: {
      ecmaVersion: 2020,
      globals: globals.browser,
    },
  },
]
