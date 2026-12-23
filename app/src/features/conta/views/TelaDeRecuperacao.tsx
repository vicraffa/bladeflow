import { View } from 'react-native'
import { Aviso } from '@/components/Aviso'
import { Botao } from '@/components/Botao'
import { Cabecalho } from '@/components/Cabecalho'
import { CampoControlado } from '@/components/CampoControlado'
import { Tela } from '@/components/Tela'
import { textos } from '../textos'
import type { RecuperacaoVM } from '../viewmodels/useRecuperacaoVM'

const t = textos.recuperacao
const tc = textos.codigo

function PassoDoTelefone({ vm }: { vm: RecuperacaoVM }) {
  return (
    <Tela>
      <Cabecalho titulo={t.titulo} subtitulo={t.subtitulo} />
      <View className="gap-4">
        {vm.erroGeral ? <Aviso tipo="erro" texto={vm.erroGeral} /> : null}
        <CampoControlado
          control={vm.formTelefone.control}
          nome="telefone"
          rotulo={t.telefone}
          placeholder={textos.entrar.telefoneExemplo}
          keyboardType="phone-pad"
          autoComplete="tel"
          textContentType="telephoneNumber"
          onSubmitEditing={vm.pedirCodigo}
        />
        <Botao
          rotulo={t.enviarCodigo}
          rotuloCarregando={t.enviando}
          carregando={vm.enviando}
          aoTocar={vm.pedirCodigo}
        />
        <Botao rotulo={t.voltar} variante="link" aoTocar={vm.voltar} />
      </View>
    </Tela>
  )
}

function PassoDoCodigo({ vm }: { vm: RecuperacaoVM }) {
  const { control } = vm.formCodigo
  return (
    <Tela>
      <Cabecalho titulo={tc.titulo} subtitulo={tc.subtitulo(vm.telefone)} />
      <View className="gap-4">
        {vm.erroGeral ? <Aviso tipo="erro" texto={vm.erroGeral} /> : null}
        {vm.aviso ? <Aviso tipo="sucesso" texto={vm.aviso} /> : null}
        <CampoControlado
          control={control}
          nome="codigo"
          rotulo={tc.codigo}
          ajuda={tc.codigoAjuda}
          keyboardType="number-pad"
          autoComplete="one-time-code"
          textContentType="oneTimeCode"
          maxLength={6}
        />
        <CampoControlado
          control={control}
          nome="novaSenha"
          rotulo={t.novaSenha}
          ajuda={t.novaSenhaAjuda}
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
          onSubmitEditing={vm.salvar}
        />
        <Botao
          rotulo={t.salvar}
          rotuloCarregando={t.salvando}
          carregando={vm.salvando}
          aoTocar={vm.salvar}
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

export function TelaDeRecuperacao({ vm }: { vm: RecuperacaoVM }) {
  return vm.passo === 'telefone' ? <PassoDoTelefone vm={vm} /> : <PassoDoCodigo vm={vm} />
}
