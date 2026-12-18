Location Tracking System
Sistema de acompanhamento do Transporte Circular do Instituto Mauá de Tecnologia
<p align="center">
<strong>{=html}Aplicação desktop cliente-servidor para consulta de
veículos, horários e acompanhamento das viagens do Transporte
Circular.</strong>{=html}
</p>
Sobre o projeto
O Location Tracking System é uma aplicação desenvolvida em Java para
apoiar os usuários do Transporte Circular do Instituto Mauá de
Tecnologia. O sistema reúne funcionalidades para motoristas, passageiros
e administração em uma solução integrada, com comunicação
cliente-servidor e persistência de dados em MySQL.

A ideia do projeto surgiu a partir de pesquisas de satisfação realizadas
na disciplina de Estatística. Entre as sugestões apresentadas pelos
participantes estava a possibilidade de consultar informações do
transporte e acompanhar os veículos em operação.

A aplicação oferece interfaces específicas para os diferentes perfis de
usuário e centraliza o processamento das operações no servidor.
Principais funcionalidades
- Autenticação de usuários e gerenciamento de contas.
- Cadastro e administração de motoristas e usuários administrativos.
- Interface do colaborador/motorista para operações relacionadas às
  viagens.
- Início e encerramento de viagens.
- Compartilhamento e registro das coordenadas informadas durante uma
  viagem.
- Consulta de veículos em operação.
- Consulta de horários do transporte.
- Visualização de informações de espera e disponibilidade, conforme o
  fluxo da aplicação.
- Reserva de veículo, declaração e cancelamento de espera pelo cliente
  do colaborador.
- Interface do passageiro com consulta de veículos, horários, espera e
  mapa.
- Administração de registros nas tabelas do sistema.
- Interface com suporte a cinco idiomas.
- Exportação criptografada de texto.
- Integração opcional com serviços do Google Maps para visualização e
  cálculo de rotas.
Sobre a localização: o sistema registra e compartilha as
coordenadas fornecidas pelo motorista pela interface. A atualização
não deve ser descrita como captura automática por GPS do dispositivo.
A disponibilidade de mapa e cálculo de rotas depende da configuração
das respectivas chaves de API e de coordenadas válidas.

Tecnologias utilizadas
  Tecnologia         Utilização
  Java               Linguagem principal da aplicação
Java Swing         Construção das interfaces gráficas
Java Sockets       Comunicação entre cliente e servidor
Threads            Tratamento concorrente das conexões
JSON               Formato das mensagens do protocolo
Gson               Serialização e desserialização de mensagens JSON
MySQL 8            Banco de dados relacional
JDBC               Integração entre Java e MySQL
DAO                Organização da camada de acesso a dados
Maven              Gerenciamento de dependências e build
TLS / PKCS12       Proteção da comunicação remota, quando habilitada
Google Maps APIs   Recursos opcionais de mapa e rotas
Arquitetura
O projeto utiliza uma arquitetura cliente-servidor, organizada em
camadas para separar interface, comunicação, regras de negócio e
persistência.
┌─────────────────────────────┐
│       CLIENT APPLICATION   │
│                             │
│  Driver App | Passenger App │
│  Java Swing                 │
└──────────────┬──────────────┘
               │
               │ Java Sockets
               │ JSON / UTF-8
               ▼
┌─────────────────────────────┐
│           SERVER            │
│                             │
│  Server                     │
│  ClientHandler              │
│  RequestHandler             │
│  Services / Business Rules  │
└──────────────┬──────────────┘
               │
               │ JDBC
               ▼
┌─────────────────────────────┐
│         DATAMANAGER         │
│                             │
│  DAOs                       │
│  DatabaseConnection         │
└──────────────┬──────────────┘
               │
               ▼
┌─────────────────────────────┐
│          MYSQL              │
│       location_tracking     │
└─────────────────────────────┘
Camadas e responsabilidades
Client
Contém as interfaces gráficas e os componentes de comunicação utilizados
pelos usuários. O projeto disponibiliza aplicações para o
colaborador/motorista e para o passageiro.
Server
É responsável por receber conexões, encaminhar requisições, executar as
regras de negócio e coordenar as operações do sistema. Cada conexão é
tratada de forma independente, permitindo o atendimento concorrente de
clientes.
DataManager
Centraliza o acesso ao banco de dados. Utiliza JDBC e classes DAO para
executar consultas e operações de persistência, mantendo o acesso aos
dados separado das interfaces e das regras de negócio.
Model
Agrupa as classes que representam as entidades e os objetos utilizados
pela aplicação.
Common
Reúne estruturas compartilhadas entre cliente e servidor, incluindo os
elementos do protocolo de comunicação.
Comunicação cliente-servidor
A comunicação é realizada por Java Sockets, com mensagens JSON
codificadas em UTF-8 e processadas com Gson.

O protocolo padroniza a troca de informações entre as aplicações. Entre
as operações contempladas estão:
- LOGIN
- START_TRIP
- UPDATE_LOCATION
- GET_ACTIVE_VEHICLES
- GET_SCHEDULE
- END_TRIP
O servidor utiliza Threads para tratar conexões simultâneas. Dessa
forma, diferentes clientes podem utilizar o sistema sem depender de um
processamento estritamente sequencial das conexões.

A especificação detalhada das mensagens, campos e respostas deve ser
consultada em
[COMMUNICATION_PROTOCOL.md](docs/COMMUNICATION_PROTOCOL.md),
quando disponível no repositório.
Banco de dados
O sistema utiliza MySQL 8 para armazenar as informações necessárias
à operação.

A camada de persistência utiliza JDBC e o padrão DAO. O repositório
contém scripts SQL para criação e configuração do banco, dados de
demonstração e criação de um usuário específico para a aplicação.

Arquivos principais:
  Arquivo                             Finalidade
  database/schema.sql               Criação do schema e das tabelas

  database/sample-data.sql          Dados de demonstração (opcional)

  database/create-app-user.sql      Criação do usuário de aplicação com
permissões limitadas
database/README.md                Orientações adicionais e migrações
O usuário dedicado à aplicação deve possuir somente as permissões
necessárias para as operações do sistema. Evite utilizar a conta
administrativa do MySQL na configuração da aplicação.
Segurança
O projeto contempla medidas para reduzir a exposição de credenciais e
proteger operações:
- Autenticação de usuários.
- Senhas armazenadas como hash, e não em texto puro.
- Configurações sensíveis fornecidas por variáveis de ambiente.
- Arquivo .env local ignorado pelo Git.
- Usuário dedicado do banco de dados com permissões restritas.
- Suporte a comunicação TLS em conexões remotas, utilizando
  certificado em formato PKCS12.
Importante: para comunicação remota segura, TLS deve ser configurado
tanto no cliente quanto no servidor, com certificado válido e nome
compatível com o endereço DNS utilizado. Não exponha arquivos .env,
senhas, keystores ou suas senhas no repositório.
Requisitos
Antes de executar o projeto, prepare o ambiente:
- JDK 26.
- Apache Maven compatível com o projeto (Maven 3.10.0 indicado na
  configuração).
- MySQL Server 8.0.
- Git.
- Visual Studio Code com Extension Pack for Java, ou outra IDE Java
  compatível.
O projeto está configurado para compilar com --release 26. Confirme
que a IDE e o Maven estão utilizando o JDK 26.
Instalação e configuração
1. Clonar o repositório
git clone https://github.com/Zenoatn/location-tracking-system.git
cd location-tracking-system
2. Configurar o banco de dados
Inicie o MySQL Server e execute o script de criação do schema:
SOURCE database/schema.sql;
Opcionalmente, carregue os dados de demonstração:
SOURCE database/sample-data.sql;
Crie o usuário específico da aplicação executando
database/create-app-user.sql. Antes de executar o script, substitua o
marcador de senha por uma senha forte e exclusiva para seu ambiente.
Execute o script de criação de usuário com uma conta administrativa do
MySQL. Não utilize essa conta administrativa nas configurações da
aplicação.

3. Configurar as variáveis de ambiente
Crie seu arquivo .env local a partir do exemplo:

PowerShell:
Copy-Item .env.example .env
Edite o .env e informe os dados de conexão com o banco e as demais
configurações exigidas pelo ambiente.

O Java não carrega arquivos .env automaticamente. As configurações de
execução do projeto no VS Code carregam esse arquivo por meio do
depurador Java. Em outras IDEs ou formas de execução, configure as
variáveis de ambiente no próprio ambiente de execução.

Nunca envie seu .env para o GitHub.
4. Compilar o projeto
Na raiz do repositório, execute:
mvn clean compile
5. Iniciar o servidor
Inicie o servidor antes de abrir as aplicações cliente.

No VS Code, utilize a configuração Servidor local no painel Run
and Debug, ou execute a classe:
br.edu.maua.server.Server
Mantenha o processo do servidor em execução enquanto os clientes
estiverem conectados.
6. Cadastrar uma conta
Para realizar o cadastro inicial de uma conta de motorista ou
administrador, execute:
br.edu.maua.datamanager.DriverAccountSetup
Selecione o perfil adequado no formulário. Para a conta administrativa
inicial, selecione ADMIN. As senhas devem atender ao requisito mínimo
de 10 caracteres e são armazenadas como hash.
7. Abrir a aplicação cliente
Com o servidor ativo e o banco configurado, execute a aplicação
correspondente ao perfil:

Colaborador / motorista:
br.edu.maua.client.driver.DriverApp
Passageiro:
br.edu.maua.client.passenger.PassengerApp
A interface legada permanece disponível pela classe:
br.edu.maua.client.ClientApp
No VS Code, também é possível utilizar a configuração Cliente local
no painel Run and Debug.
Configuração de mapas e rotas
Os recursos de mapa e cálculo de rotas dependem de chaves válidas das
APIs do Google Maps e de coordenadas confirmadas no arquivo .env.

As configurações documentadas incluem:
- MAPS_STATIC_API_KEY
- GOOGLE_MAPS_ROUTES_API_KEY
Consulte .env.example para verificar os nomes e formatos esperados das
configurações. Habilite as APIs correspondentes no projeto Google Cloud
e restrinja as chaves conforme as recomendações do provedor.

Sem essas chaves, os recursos que dependem dos serviços de mapas podem
ficar indisponíveis; as demais funcionalidades do sistema continuam
disponíveis.
Comunicação remota com TLS
Para conexões remotas, habilite TLS no cliente e no servidor:
SERVER_TLS_ENABLED=true
No servidor, configure também o caminho e a senha do keystore PKCS12:
SERVER_TLS_KEYSTORE_PATH=
SERVER_TLS_KEYSTORE_PASSWORD=
Utilize um certificado cujo nome corresponda ao DNS utilizado pelo
cliente. Mantenha o keystore e sua senha fora do controle de versão.

Em ambiente local de desenvolvimento, a configuração de exemplo utiliza
TCP sem TLS. Não utilize essa configuração sem criptografia em redes não
confiáveis.
Estrutura do repositório
location-tracking-system/
│
├── src/
│   ├── main/
│   │   ├── java/br/edu/maua/
│   │   │   ├── client/
│   │   │   │   ├── interfaces/
│   │   │   │   └── communication/
│   │   │   ├── server/
│   │   │   │   ├── services/
│   │   │   │   ├── Server.java
│   │   │   │   ├── ClientHandler.java
│   │   │   │   └── RequestHandler.java
│   │   │   ├── datamanager/
│   │   │   │   ├── dao/
│   │   │   │   └── DatabaseConnection.java
│   │   │   ├── model/
│   │   │   └── common/
│   │   │       └── protocol/
│   │   └── resources/
│   │       └── languages/
│   └── test/
│       └── java/
│
├── database/
│   ├── schema.sql
│   ├── sample-data.sql
│   ├── create-app-user.sql
│   └── README.md
│
├── docs/
│   ├── ARCHITECTURE.md
│   ├── COMMUNICATION_PROTOCOL.md
│   ├── DEVELOPMENT_GUIDE.md
│   └── ...
│
├── .env.example
├── .gitignore
├── pom.xml
└── README.md
Executar e utilizar
Para utilizar o sistema localmente, siga esta ordem:
1. Inicie o MySQL.
2. Configure o schema e o usuário de aplicação.
3. Configure as variáveis de ambiente.
4. Compile o projeto com Maven.
5. Inicie o servidor.
6. Cadastre ou utilize uma conta válida.
7. Abra a aplicação de motorista/colaborador ou passageiro.
8. Utilize as funcionalidades disponíveis de acordo com o perfil
   autenticado.
O servidor deve permanecer ativo para que os clientes possam realizar
operações que dependem da comunicação com ele.
Documentação adicional
Consulte os documentos presentes em docs/ e database/ para
informações complementares sobre:
- Arquitetura da aplicação.
- Protocolo de comunicação.
- Orientações de desenvolvimento.
- Estrutura e configuração do banco de dados.
- Implantação e configuração de ambiente.
Status do projeto
Projeto concluído e operacional.

O Location Tracking System foi desenvolvido como uma aplicação
integrada, com cliente, servidor e banco de dados, e encontra-se
funcional para utilização conforme as configurações do ambiente.

Os recursos que dependem de serviços externos, como mapas e rotas,
exigem as respectivas chaves de API. Para execução remota com
comunicação protegida, é necessário configurar TLS e os certificados
correspondentes.
Contexto acadêmico
Projeto desenvolvido no âmbito da graduação em Engenharia da
Computação do Instituto Mauá de Tecnologia, com foco na aplicação
prática de conceitos de programação, redes de computadores, arquitetura
cliente-servidor, concorrência, banco de dados e desenvolvimento de
interfaces gráficas.
Autor e repositório
GitHub: Zenoatn

Repositório: Location Tracking
System
<p align="center">
Desenvolvido como projeto acadêmico de Engenharia da Computação ---
Instituto Mauá de Tecnologia.
</p>
