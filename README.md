# MultiPedidos

Aplicativo comercial para criação e gestão de pedidos de venda, desenvolvido com **Kotlin Multiplatform (KMP)** e **Compose Multiplatform**. Projetado com arquitetura **offline-first**, permite montar pedidos, negociar valores e gerar notas em PDF mesmo sem conexão com a internet, sincronizando os dados com a nuvem assim que houver sinal.

---

## Telas do Aplicativo

![Telas do Aplicativo MultiPedidos](docs/prints/telas_multipedidos.png)
*Fluxo do sistema: 1. Seleção de Clientes (com busca por CNPJ) • 2. Catálogo de Produtos por Categoria • 3. Confirmação e Ajuste de Pedido • 4. Histórico e Emissão de Notas em PDF.*

---

## Principais Funcionalidades

- **Funcionamento Offline-First com Sincronização na Nuvem:** todos os dados ficam salvos localmente em banco SQLite (Room) e são sincronizados com o Cloud Firestore de forma transparente ou pelo botão **Sync**.
- **Controle de Acesso por Perfil (Admin e Usuário):**
    - **Administrador:** cadastra, edita e remove clientes (CNPJs) e produtos, realiza importação de catálogos em lote e visualiza/gerencia todos os pedidos.
    - **Usuário (Vendedor):** consulta clientes e catálogo, cria, edita e exclui apenas os próprios pedidos.
- **Negociação de Preço por Pedido:** permite ajustar manualmente o valor de um produto durante a montagem do pedido sem alterar o preço oficial do catálogo.
- **Cálculo de Embalagens (UN, CX, FD, KG):** exibe automaticamente o valor proporcional por unidade em caixas e fardos, com filtros rápidos por categoria.
- **Importação em Lote (Admin):** cadastra ou atualiza dezenas de produtos de uma vez colando uma lista formatada, sem duplicar itens já existentes.
- **Nota de Pedido em PDF:** gera e compartilha o resumo completo do pedido em PDF diretamente pelo celular (WhatsApp, e-mail, etc.).
- **Aviso Automático de Atualização:** notifica os usuários dentro do app sempre que uma nova versão estiver disponível para download direto.

---

## Instruções de Uso

### 1. Instalação (Android)
1. Acesse a aba [**Releases**](https://github.com/EduardoSchwantz/MultiPedidos/releases) deste repositório e baixe o arquivo `.apk` da versão mais recente.
2. Abra o arquivo baixado no celular. Caso seja a primeira instalação fora da Play Store, autorize a opção **"Instalar apps desconhecidos"** para o seu navegador.
3. Conclua a instalação e abra o **MultiPedidos**.

### 2. Login e Acesso
O acesso ao aplicativo é restrito a contas previamente cadastradas pelo administrador.
1. Na tela inicial, informe o **e-mail** e a **senha** fornecidos.
2. A sessão permanece salva no aparelho até que você toque em **Sair**.
3. Ao entrar, o aplicativo sincroniza automaticamente a lista atualizada de clientes, produtos e pedidos.

### 3. Como Montar e Gerenciar Pedidos (Vendedor e Admin)
1. **Escolher o cliente:** na aba **Clientes**, utilize a busca por nome ou CNPJ e toque no cliente desejado (ou no botão **Novo Pedido**).
2. **Adicionar produtos:** filtre por nome ou categoria e informe as quantidades usando os botões **`-`**, **`+`** ou digitando diretamente no campo numérico.
3. **Alterar valor no pedido (opcional):** toque em **Alterar preço** abaixo do nome do produto para informar um valor negociado exclusivo para aquele pedido. O cálculo unitário e o subtotal são atualizados na hora.
4. **Finalizar e gerar PDF:** toque em **Finalizar**, revise os itens, adicione observações (opcional) e confirme em **Salvar e Gerar PDF** para compartilhar a nota.
5. **Editar ou excluir pedidos:** na aba **Pedidos** (ou **Meus Pedidos**), toque em **Compartilhar PDF** para reenviar a nota ou em **Editar** para ajustar quantidades, preços ou excluir o pedido.
6. **Sincronização:** o envio para a nuvem ocorre automaticamente sempre que houver internet. Para forçar a atualização manual a qualquer momento, toque em **Sync** no topo da tela.

### 4. Recursos Exclusivos do Administrador
- **Cadastro de Clientes e Produtos:** use o botão **`+ Novo`** nas abas **Clientes** e **Produtos** para incluir registros, ou **Editar / Excluir** em cada cartão.
- **Importar Lista de Produtos:** na aba **Produtos**, toque em **Importar Lista** e cole os itens (um por linha) no formato:
  ```text
  Nome; Preço; Unidade; QtdCaixa; Categoria
  ```
  *Exemplo:*
  ```text
  Lava Roupas 1,6kg (12un); 134,90; CX; 12; Lava Roupas em Pó
  Detergente Neutro 500ml; 2,49; UN; 1; Detergentes
  ```
  *(Produtos com o mesmo nome já cadastrado têm seus dados atualizados automaticamente sem duplicação.)*

### 5. Atualizações do Aplicativo
Sempre que uma nova versão for publicada, o aplicativo exibirá o aviso **Atualização Disponível** ao abrir. Basta tocar em **Atualizar agora** para baixar o novo `.apk` e instalar por cima da versão atual, mantendo seu login e seus dados salvos.

---

## Tecnologias Utilizadas

- **Linguagem:** Kotlin (Kotlin Multiplatform)
- **Interface:** Compose Multiplatform + Material 3
- **Banco de Dados Local:** Room (KMP) + SQLite (`BundledSQLiteDriver`)
- **Backend / Nuvem:** Firebase Authentication e Cloud Firestore
- **Exportação:** Geração e compartilhamento nativo de PDF

---

## Executando o Projeto Localmente (Desenvolvedores)

Por motivos de segurança, o arquivo de configuração do Firebase não está versionado neste repositório. Para compilar o projeto no seu ambiente:

1. Clone o repositório:
   ```bash
   git clone [https://github.com/EduardoSchwantz/MultiPedidos.git](https://github.com/EduardoSchwantz/MultiPedidos.git)
   ```
2. Crie um projeto no [Firebase Console](https://console.firebase.google.com/), ative **Authentication (E-mail/senha)** e o **Cloud Firestore**.
3. Registre o aplicativo Android com o pacote `com.multipedidos.app`, baixe o arquivo `google-services.json` e coloque-o em:
   ```text
   androidApp/google-services.json
   ```
4. Defina o e-mail do administrador em `CloudSyncService.android.kt` (`ADMIN_EMAIL`) e configure as regras de segurança do Firestore para as coleções `clientes`, `produtos`, `pedidos` e `config/app_update`.
5. Sincronize o Gradle e execute pelo **Android Studio**.

---

## Interesse em Usar ou Contato

Tem interesse em utilizar o **MultiPedidos** na sua empresa, solicitar uma conta de demonstração ou tirar dúvidas sobre o projeto? Entre em contato por e-mail:

- **E-mail:** [seu-email@exemplo.com](mailto:seu-email@exemplo.com)
- **Desenvolvedor:** Eduardo Schwantz ([GitHub](https://github.com/EduardoSchwantz))