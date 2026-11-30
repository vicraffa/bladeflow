import { Lock } from 'lucide-react'
import { Link } from 'react-router'
import { Aviso } from '@/components/ui/aviso'
import { Button } from '@/components/ui/button'
import { Campo } from '@/components/ui/campo'
import { Input } from '@/components/ui/input'
import { textos } from '../textos'
import type { LoginVM } from '../viewmodels/useLoginVM'
import { LayoutDeAcesso } from './LayoutDeAcesso'

export function TelaDeLogin({ form, enviar, enviando, erroGeral, sessaoEncerrada }: LoginVM) {
  const { register, formState } = form
  const t = textos.login
  return (
    <LayoutDeAcesso>
      <form onSubmit={enviar} noValidate className="flex flex-col gap-5">
        <div className="flex flex-col gap-1">
          <h1 className="text-2xl font-semibold">{t.titulo}</h1>
          <p className="text-sm text-muted-foreground">{t.subtitulo}</p>
        </div>
        {sessaoEncerrada && !erroGeral && <Aviso>{t.sessaoEncerrada}</Aviso>}
        <Campo id="telefone" rotulo={t.telefone} erro={formState.errors.telefone?.message}>
          <Input
            type="tel"
            inputMode="tel"
            autoComplete="username"
            placeholder={t.telefoneExemplo}
            {...register('telefone')}
          />
        </Campo>
        <Campo id="senha" rotulo={t.senha} erro={formState.errors.senha?.message}>
          <Input type="password" autoComplete="current-password" {...register('senha')} />
        </Campo>
        {erroGeral && (
          <p role="alert" className="text-sm text-destructive">
            {erroGeral}
          </p>
        )}
        <Button type="submit" disabled={enviando} className="w-full">
          {enviando ? t.entrando : t.entrar}
        </Button>
        <Button asChild variant="ghost" className="w-full">
          <Link to="/recuperar-senha">{t.esqueci}</Link>
        </Button>
        <p className="flex gap-2 text-xs text-muted-foreground">
          <Lock className="size-4 shrink-0" aria-hidden />
          {t.primeiroAcesso}
        </p>
      </form>
    </LayoutDeAcesso>
  )
}
