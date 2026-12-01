# FitForge

App Android pessoal de treino, focado em **constância** e em **emagrecer**, com treinos de academia e também de casa (calistenia, peso corporal, HIIT). Tudo offline: sem login, sem servidor, os dados ficam no celular.

> Uso pessoal, não está na Play Store.

## O que já tem

| Fase | Conteúdo | Status |
|---|---|---|
| 1 | Projeto base, tema escuro/claro, navegação, banco com **920 exercícios** (240 em português), biblioteca com busca e filtros, detalhe do exercício, exercícios personalizados com foto e vídeo | ✅ |
| 2 | Montador de treinos (arrastar, bi-set, circuito, intervalado, EMOM), 11 treinos prontos, modo treino com timer de descanso que funciona de tela bloqueada, Tabata/EMOM, registro (feito/parcial/pulado) e histórico | ✅ |
| 3 | Calendário (feito/parcial/pulado), sequência em semanas batendo a meta, meta semanal editável, gráficos de frequência, volume e evolução por exercício, recordes pessoais com comemoração no treino, peso e medidas com gráfico | ✅ |
| 4 | Backup/restauração em JSON, onboarding com IMC e gasto calórico, gerador de plano semanal por regras, agenda da semana, lembretes, animações de entrada | ✅ |

## Stack

Kotlin · Jetpack Compose · Material 3 · MVVM · Hilt · Coroutines/Flow · Room · DataStore · Navigation Compose (rotas tipadas) · Coil 3 · Vico.
As animações (confete, chama do streak, estados vazios) são feitas em Compose nativo.

- `minSdk` 26 (Android 8), `targetSdk`/`compileSdk` 37
- AGP 9.5 · Kotlin 2.4 · Gradle 9.9 · JDK 17

## Estrutura

```
app/src/main/
├─ assets/exercises.json        base de exercícios já normalizada (gerada pelo script)
└─ java/app/fitforge/
   ├─ data/      db (Room), seed, prefs (DataStore), repo, images (cache offline)
   ├─ session/   sessão ativa (estado persistido), foreground service e alertas
   ├─ domain/    modelos e regras (categorias, músculos, equipamentos…)
   ├─ di/        módulos Hilt
   └─ ui/        theme, components, navigation, screens/*
data-src/                       fontes da base de exercícios
├─ free-exercise-db.json        dataset original (domínio público)
├─ traducao/*.json              nome e instruções em português
├─ extras.json                  exercícios extras de casa/calistenia/HIIT
├─ pictogramas.json             bonecos (pose inicial/final) dos extras sem foto
└─ templates.json               treinos prontos
tools/build_exercises.py        junta tudo e gera assets/exercises.json e assets/templates.json
tools/pictograms.py             gera os pictogramas (python3 tools/pictograms.py --preview p.png)
```

### Modo treino

- A sessão em andamento é gravada no banco a cada série (plano congelado + estado + séries). Fechar o app, girar a tela ou o Android matar o processo não perde nada: ao abrir de novo, o app volta para a sessão.
- Os timers guardam o horário de término (não um contador), e um *foreground service* com notificação mantém o descanso e o intervalado rodando de tela bloqueada, com bipe 3-2-1, vibração e aviso no fim. A notificação tem +15s e Pular.
- Reps e carga vêm preenchidos com a última vez que você fez o exercício, e o valor anterior aparece ao lado.
- Ao salvar um treino ou adicionar exercícios, as imagens deles são baixadas para dentro do app (funciona offline na academia).

### Progresso

- **Sequência**: semanas seguidas batendo a meta semanal (padrão 3 treinos, ajustável na aba Progresso). Dias de descanso não quebram a sequência; dois treinos no mesmo dia contam um.
- **Recordes**: maior carga, melhor força estimada (1RM por Epley), mais repetições (peso corporal) e mais tempo. Só conta como recorde quando já existe histórico do exercício.
- Gráficos com [Vico](https://github.com/patrykandpatrick/vico) 3.

### Plano e perfil

- **Onboarding** (abre na primeira vez; Perfil > editar): objetivo, sexo/idade/altura/peso, experiência, local (casa, academia ou os dois), equipamento de casa, dias por semana, quais dias e tempo por treino.
- **IMC e gasto diário** (Mifflin-St Jeor × fator pelos dias de treino), só informativos.
- **Gerador de plano** (`domain/plan/PlanGenerator.kt`): escolhe a divisão pela meta e pelos dias, monta cada treino por padrões de movimento com listas de exercícios em ordem de preferência, filtradas por local, equipamento e nível, e ajusta séries/reps/descanso ao objetivo e ao tempo. "Os dois" = força na academia, HIIT/circuito em casa. Os treinos gerados ficam editáveis; gerar de novo só troca os gerados.
- **Lembretes**: horário e dias (padrão: os do plano); não avisam se você já treinou no dia.

### Backup

Perfil > **Backup dos dados**: exporta um JSON com tudo (preferências, perfil, plano, favoritos, exercícios próprios com fotos, treinos, sessões, séries, peso e medidas). Importar substitui os dados do app pelo arquivo (pede confirmação e mostra o que tem nele).

Para o celular conectado no PC: `tools/instala-celular.sh` copia o banco do app via `adb run-as` para `~/Eduardo/backups/fitforge/<data-hora>/`, confere a integridade e só então instala o APK (`--so-backup` só copia).

### Base de exercícios

A base vem do [free-exercise-db](https://github.com/yuhonas/free-exercise-db) (domínio público). Cada exercício tem duas fotos (início e fim do movimento), que o app alterna em loop para parecer uma animação. Os exercícios extras sem foto ganharam pictogramas vetoriais (boneco interpolando entre a pose inicial e a final), desenhados em Compose. As imagens são carregadas da URL raw do GitHub e ficam em cache. As dos exercícios usados nos treinos são baixadas para dentro do app, para funcionar sem internet na academia. Em **Perfil → Imagens offline** dá para baixar a biblioteca inteira.

Para mudar traduções ou extras, edite os arquivos em `data-src/`, rode `python3 tools/build_exercises.py` e aumente `SEED_VERSION` no script. Assim o app atualiza a base na próxima abertura, mantendo favoritos e exercícios próprios.

## Compilar

Pré-requisitos: JDK 17 e Android SDK (variável `ANDROID_HOME` ou `local.properties` com `sdk.dir=...`).

```bash
./gradlew assembleDebug
# APK em app/build/outputs/apk/debug/app-debug.apk

./gradlew testDebugUnitTest   # testes de unidade
```

Com o celular ligado no USB (depuração USB ativa):

```bash
./gradlew installDebug
```

## Instalar o APK pelo GitHub

1. Cada push na `main` dispara o workflow **APK debug** (aba *Actions*).
2. Abra a execução mais recente e baixe o artifact `FitForge-AAAAMMDD-xxxxxxx` (é um `.zip` com o `app-debug.apk`).
3. No celular, abra o APK e permita "instalar apps desconhecidos" para o navegador ou gerenciador de arquivos.

O APK do GitHub e o compilado localmente usam a **mesma chave de debug** (`app/debug.keystore`, versionada de propósito). Por isso um instala por cima do outro sem perder os dados.

## Licenças

- Código: uso pessoal.
- Exercícios e imagens: free-exercise-db, Unlicense (domínio público).
- Fonte Sora: SIL Open Font License.
