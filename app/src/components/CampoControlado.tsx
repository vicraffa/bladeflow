import { Controller, type Control, type FieldValues, type Path } from 'react-hook-form'
import { Campo, type CampoProps } from './Campo'

interface CampoControladoProps<T extends FieldValues> extends Omit<
  CampoProps,
  'valor' | 'aoMudar' | 'erro' | 'onBlur'
> {
  control: Control<T>
  nome: Path<T>
}

/** `Campo` ligado a um formulário do react-hook-form. */
export function CampoControlado<T extends FieldValues>({
  control,
  nome,
  ...resto
}: CampoControladoProps<T>) {
  return (
    <Controller
      control={control}
      name={nome}
      render={({ field, fieldState }) => (
        <Campo
          {...resto}
          valor={typeof field.value === 'string' ? field.value : ''}
          aoMudar={field.onChange}
          onBlur={field.onBlur}
          erro={fieldState.error?.message}
        />
      )}
    />
  )
}
