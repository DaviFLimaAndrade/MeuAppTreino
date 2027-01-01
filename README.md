# Meu Treino

App Android (Kotlin + Jetpack Compose) para registrar treino e dieta.

## Telas

- **Hoje**: o dia em ordem de horário (dentes, pele, cabelo, refeições e treino) para marcar o que foi feito, com sequência e gráfico de constância. "Editar rotina" muda horários, itens, dias da semana e liga ou desliga cada lembrete. Mostra também a próxima lavagem (com a máscara da semana) e o próximo corte de cabelo.
- **Treino**: escolha Lower A, Upper A, Lower B ou Upper B e toque em "Iniciar treino". Cada exercício já mostra a meta de carga de hoje. Para salvar um exercício é obrigatório marcar se foi fácil, médio ou pesado: é isso que calcula a próxima meta. No fim, "Finalizar treino" mostra o tempo e o que sobe na próxima vez. Iniciar um treino diferente do previsto ajusta o ciclo de 2 dias de treino e 2 de descanso. Fora do treino, tocar num exercício só edita (nome, carga, séries). O botão + adiciona exercícios.
- **Corpo**: boneco 3D, masculino ou feminino, que gira com o dedo, com cada músculo colorido pela carga média, e a lista de médias e máximos.
- **Dieta**: plano alimentar com caixas para marcar o que já comeu e contador de água (meta de 3 L). Tudo é desmarcado sozinho quando vira o dia. Use "Editar lista" para remover itens e o botão + para adicionar.

Ao finalizar um treino, completar o dia, a dieta, a água ou um bloco da rotina, e ao chegar a 3, 7, 14, 21, 30... dias seguidos, o app comemora com confete e um mascote. Cada conquista comemora uma vez por dia, e quem desliga as animações do Android vê só o aviso.

Os dados ficam salvos só no celular.

## Como instalar

1. Abra o Android Studio e vá em **File > Open**, escolhendo a pasta `MeuTreino`.
2. Espere o Gradle sincronizar. Na primeira vez ele baixa as dependências e pode demorar alguns minutos.
3. Escolha uma das opções:
   - **Celular no cabo (USB)**: ative a Depuração USB no celular (Configurações > Sobre o telefone > toque 7x em "Número da versão" > Opções do desenvolvedor > Depuração USB), conecte o cabo e clique em **Run ▶**.
   - **Gerar APK**: vá em **Build > Build App Bundle(s) / APK(s) > Build APK(s)**. O arquivo sai em `app/build/outputs/apk/debug/app-debug.apk`. Mande o arquivo para o celular e abra para instalar (o Android vai pedir para permitir "instalar apps desconhecidos").

Requisitos: Android Studio Ladybug (2024.2) ou mais novo. O celular precisa ter Android 8.0 ou mais novo.

## Créditos

Os bonecos 3D (`app/src/main/res/raw/corpo*.bin`) partem da malha do [MakeHuman](https://github.com/makehumancommunity/makehuman), liberada em CC0. Os scripts em `ferramentas/corpo3d` dividem os músculos, dão o relevo e geram os arquivos.

As imagens dos exercícios (`drawable-nodpi/ex_*`) vêm do [open-exercise-illustrations](https://github.com/hitmanrepo/open-exercise-illustrations) (commit `2786aef`), em CC0. São ilustrações feitas com IA e não revisadas por um profissional de educação física.
