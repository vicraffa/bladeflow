// Gera src/gerado/esquema.d.ts a partir do openapi.json versionado (ADR-0005, ADR-0019).
// O arquivo gerado não vai para o git: o openapi.json é a fonte, e o CI da API garante que ele
// acompanha o código.
import { mkdir, readFile, writeFile } from 'node:fs/promises'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import openapiTS, { astToString } from 'openapi-typescript'

const raiz = join(dirname(fileURLToPath(import.meta.url)), '..')
const entrada = join(raiz, 'openapi.json')
const saida = join(raiz, 'src', 'gerado', 'esquema.d.ts')

const documento = JSON.parse(await readFile(entrada, 'utf8'))
const ast = await openapiTS(documento, { alphabetize: true })
const cabecalho =
  '// Gerado por scripts/gerar.mjs a partir de openapi.json. Não edite; não vai para o git.\n'
await mkdir(dirname(saida), { recursive: true })
await writeFile(saida, cabecalho + astToString(ast))
