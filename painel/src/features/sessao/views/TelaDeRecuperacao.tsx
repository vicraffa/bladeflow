import { Link } from 'react-router'
import { Aviso } from '@/components/ui/aviso'
import { Button } from '@/components/ui/button'
import { Campo } from '@/components/ui/campo'
import { Input } from '@/components/ui/input'
import { textos } from '../textos'
import type { RecuperacaoDeSenhaVM } from '../viewmodels/useRecuperacaoDeSenhaVM'
import { LayoutDeAcesso } from './LayoutDeAcesso'

export function TelaDeRecuperacao(vm: RecuperacaoDeSenhaVM) {
  const t = textos.recuperacao
  return (
    <LayoutDeAcesso>
      <div className="flex flex-col gap-5">
        <div className="flex flex-col gap-1">
          <h1 className="text-2xl font-semibold">{t.titulo}</h1>
          <p className="text-sm text-muted-foreground">
            {vm.passo === 'telefone' ? t.subtituloTelefone : t.subtituloCodigo}
          </p>
        </div>

        {vm.passo === 'telefone' ? (
          <form onSubmit={vm.pedirCodigo} noValidate className="flex flex-col gap-5">
            <Campo
              id="telefone"
              rotulo={t.telefone}
              erro={vm.formTelefone.formState.errors.telefone?.message}
            >
              <Input
                type="tel"
                inputMode="tel"
                autoComplete="username"
                placeholder={textos.login.telefoneExemplo}
                {...vm.formTelefone.register('telefone')}
              />
            </Campo>
            {vm.erroGeral && (
              <p role="alert" className="text-sm text-destructive">
                {vm.erroGeral}
              </p>
            )}
            <Button type="submit" disabled={vm.enviando} className="w-full">
              {vm.enviando ? t.enviando : t.enviarCodigo}
            </Button>
          </form>
        ) : (
          <form onSubmit={vm.salvar} noValidate className="flex flex-col gap-5">
            <Aviso>{t.codigoEnviado}</Aviso>
            <Campo
              id="codigo"
              rotulo={t.codigo}
              ajuda={t.codigoAjuda}
              erro={vm.formCodigo.formState.errors.codigo?.message}
            >
              <Input
                inputMode="numeric"
                autoComplete="one-time-code"
                maxLength={6}
                {...vm.formCodigo.register('codigo')}
              />
            </Campo>
            <Campo
              id="novaSenha"
              rotulo={t.novaSenha}
              ajuda={t.novaSenhaAjuda}
              erro={vm.formCodigo.formState.errors.novaSenha?.message}
            >
              <Input
                type="password"
                autoComplete="new-password"
                {...vm.formCodigo.register('novaSenha')}
              />
            </Campo>
            <Campo
              id="confirmacao"
              rotulo={t.confirmarSenha}
              erro={vm.formCodigo.formState.errors.confirmacao?.message}
            >
              <Input
                type="password"
                autoComplete="new-password"
                {...vm.formCodigo.register('confirmacao')}
              />
            </Campo>
            {vm.erroGeral && (
              <p role="alert" className="text-sm text-destructive">
                {vm.erroGeral}
              </p>
            )}
            <Button type="submit" disabled={vm.enviando} className="w-full">
              {vm.enviando ? t.salvando : t.salvar}
            </Button>
            <Button variant="ghost" className="w-full" onClick={vm.usarOutroNumero}>
              {t.outroNumero}
            </Button>
          </form>
        )}

        <Button asChild variant="link" className="self-center">
          <Link to="/login">{t.voltar}</Link>
        </Button>
      </div>
    </LayoutDeAcesso>
  )
}
