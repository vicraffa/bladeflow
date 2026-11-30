import base from '@bladeflow/config-eslint'
import mvvm from '@bladeflow/config-eslint/mvvm'
import react from '@bladeflow/config-eslint/react'

export default [
  ...base,
  ...react,
  ...mvvm,
  {
    // Componentes do shadcn/ui exportam variantes junto do componente.
    files: ['src/components/ui/**/*.tsx'],
    rules: { 'react-refresh/only-export-components': 'off' },
  },
]
