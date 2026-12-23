import { Text, View } from 'react-native'
import { Aviso } from '@/components/Aviso'
import { Botao } from '@/components/Botao'
import { Cabecalho } from '@/components/Cabecalho'
import { CampoControlado } from '@/components/CampoControlado'
import { Tela } from '@/components/Tela'
import { textos } from '../textos'
import type { EntrarVM } from '../viewmodels/useEntrarVM'

const t = textos.entrar

export function TelaDeEntrada({ vm }: { vm: EntrarVM }) {
  const { control } = vm.form
  return (
    <Tela>
      <Cabecalho titulo={t.titulo} subtitulo={t.subtitulo} />
      <View className="gap-4">
        {vm.erroGeral ? <Aviso tipo="erro" texto={vm.erroGeral} /> : null}
        <CampoControlado
          control={control}
          nome="telefone"
          rotulo={t.telefone}
          placeholder={t.telefoneExemplo}
          keyboardType="phone-pad"
          autoComplete="tel"
          textContentType="telephoneNumber"
        />
        <CampoControlado
          control={control}
          nome="senha"
          rotulo={t.senha}
          secureTextEntry
          autoComplete="current-password"
          textContentType="password"
          onSubmitEditing={vm.enviar}
        />
        <Botao
          rotulo={t.entrar}
          rotuloCarregando={t.entrando}
          carregando={vm.enviando}
          aoTocar={vm.enviar}
        />
        <Botao rotulo={t.esqueci} variante="link" aoTocar={vm.irParaRecuperacao} />
      </View>
      <View className="mt-auto gap-3">
        <Aviso texto={t.primeiroAcesso} />
        <View className="flex-row items-center justify-center">
          <Text className="text-sm text-muted-foreground">{t.semConta}</Text>
          <Botao rotulo={t.criarConta} variante="link" aoTocar={vm.irParaCadastro} />
        </View>
      </View>
    </Tela>
  )
}
