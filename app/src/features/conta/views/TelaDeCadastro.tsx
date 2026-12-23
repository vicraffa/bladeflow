import { Controller } from 'react-hook-form'
import { View } from 'react-native'
import { Aviso } from '@/components/Aviso'
import { Botao } from '@/components/Botao'
import { Cabecalho } from '@/components/Cabecalho'
import { CaixaDeSelecao } from '@/components/CaixaDeSelecao'
import { CampoControlado } from '@/components/CampoControlado'
import { Tela } from '@/components/Tela'
import { textos } from '../textos'
import type { CadastroVM } from '../viewmodels/useCadastroVM'

const t = textos.cadastro
const tc = textos.codigo

function PassoDosDados({ vm }: { vm: CadastroVM }) {
  const { control } = vm.formDados
  return (
    <Tela>
      <Cabecalho titulo={t.titulo} subtitulo={t.subtitulo} />
      <View className="gap-4">
        {vm.erroGeral ? <Aviso tipo="erro" texto={vm.erroGeral} /> : null}
        <CampoControlado
          control={control}
          nome="nome"
          rotulo={t.nome}
          placeholder={t.nomeExemplo}
          autoComplete="name"
          textContentType="name"
          autoCapitalize="words"
        />
        <CampoControlado
          control={control}
          nome="telefone"
          rotulo={t.telefone}
          placeholder={textos.entrar.telefoneExemplo}
          keyboardType="phone-pad"
          autoComplete="tel"
          textContentType="telephoneNumber"
        />
        <CampoControlado
          control={control}
          nome="senha"
          rotulo={t.senha}
          ajuda={t.senhaAjuda}
          secureTextEntry
          autoComplete="new-password"
          textContentType="newPassword"
        />
        <CampoControlado
          control={control}
          nome="confirmacao"
          rotulo={t.confirmarSenha}
          secureTextEntry
          autoComplete="new-password"
          textContentType="newPassword"
        />
        {vm.versaoTermos ? (
          <Controller
            control={control}
            name="aceite"
            render={({ field, fieldState }) => (
              <CaixaDeSelecao
                rotulo={t.termos(vm.versaoTermos ?? '')}
                marcada={field.value}
                aoMudar={field.onChange}
                erro={fieldState.error?.message}
              />
            )}
          />
        ) : (
          <Aviso texto={vm.termosCarregando ? t.termosCarregando : t.termosIndisponiveis} />
        )}
        <Botao
          rotulo={t.continuar}
          rotuloCarregando={t.enviando}
          carregando={vm.enviando}
          desabilitado={!vm.versaoTermos}
          aoTocar={vm.continuar}
        />
        <Botao rotulo={t.jaTenhoConta} variante="link" aoTocar={vm.irParaEntrada} />
      </View>
    </Tela>
  )
}

function PassoDoCodigo({ vm }: { vm: CadastroVM }) {
  return (
    <Tela>
      <Cabecalho titulo={tc.titulo} subtitulo={tc.subtitulo(vm.telefone)} />
      <View className="gap-4">
        {vm.erroGeral ? <Aviso tipo="erro" texto={vm.erroGeral} /> : null}
        {vm.aviso ? <Aviso tipo="sucesso" texto={vm.aviso} /> : null}
        <CampoControlado
          control={vm.formCodigo.control}
          nome="codigo"
          rotulo={tc.codigo}
          ajuda={tc.codigoAjuda}
          keyboardType="number-pad"
          autoComplete="one-time-code"
          textContentType="oneTimeCode"
          maxLength={6}
          onSubmitEditing={vm.confirmarCodigo}
        />
        <Botao
          rotulo={tc.confirmar}
          rotuloCarregando={tc.confirmando}
          carregando={vm.confirmando}
          aoTocar={vm.confirmarCodigo}
        />
        <Botao
          rotulo={tc.reenviar}
          variante="secundario"
          carregando={vm.reenviando}
          aoTocar={vm.reenviar}
        />
        <Botao rotulo={tc.outroNumero} variante="link" aoTocar={vm.usarOutroNumero} />
      </View>
    </Tela>
  )
}

export function TelaDeCadastro({ vm }: { vm: CadastroVM }) {
  return vm.passo === 'dados' ? <PassoDosDados vm={vm} /> : <PassoDoCodigo vm={vm} />
}
