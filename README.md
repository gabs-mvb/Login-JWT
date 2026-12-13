# Sistema de login e cadastro com JWT

API de autenticação com Java 17, Spring Boot 3.5.16, Spring Security 6.5, JPA e MySQL. Os testes usam H2 em memória.

## Autenticação

O login continua em `POST /usuarios/login`, com o token no campo `token` da resposta. A emissão usa `JwtEncoder`/Nimbus e a validação usa o OAuth2 Resource Server do Spring Security. Não é necessário um servidor OAuth externo para este fluxo.

- Assinatura HS256 com chave aleatória de pelo menos 32 bytes, configurada em Base64.
- Validade padrão de 15 minutos, configurada como `Duration` (por exemplo, `15m` ou `1h`).
- Validação da assinatura, algoritmo, emissor (`iss`), destinatário (`aud`), sujeito (`sub`), emissão (`iat`), expiração (`exp`) e início de validade (`nbf`, quando presente). Os relógios devem estar sincronizados; não há tolerância adicional.
- `sub` contém o ID estável do usuário; o token não contém senha, CPF ou telefone.
- Sem sessão HTTP: envie `Authorization: Bearer <token>` em cada requisição.
- O usuário é consultado no banco em cada requisição autenticada. Desativação, exclusão e mudanças de permissão passam a valer na próxima requisição.
- Senhas continuam usando BCrypt. Login inválido ou conta inativa retorna `401`; usuário autenticado sem permissão recebe `403`.
- Apenas cadastro e login são públicos. A API não usa cookies de autenticação; por isso CSRF está desabilitado. Não há origens CORS externas liberadas por padrão.

HS256 atende a esta aplicação, que emite e valida seus próprios tokens. Se serviços independentes precisarem validar tokens, prefira assinatura assimétrica e distribuição de chaves públicas por um provedor de identidade.

## Executar localmente

Requisitos: JDK 17 e MySQL com um banco `teste` já criado. O Maven Wrapper incluído baixa o Maven; não é necessário instalá-lo separadamente.

Configure as variáveis na mesma sessão do terminal que executará a aplicação.

### PowerShell

```powershell
# Gere uma chave aleatória para desenvolvimento, sem imprimi-la.
$jwtKeyBytes = New-Object byte[] 32
$jwtRandom = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$jwtRandom.GetBytes($jwtKeyBytes)
$jwtRandom.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($jwtKeyBytes)

$env:DB_URL = "jdbc:mysql://localhost:3306/teste"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "sua-senha-local"

.\mvnw.cmd spring-boot:run
```

### Linux/macOS

```bash
export JWT_SECRET="$(openssl rand -base64 32)"
export DB_URL="jdbc:mysql://localhost:3306/teste"
export DB_USERNAME="root"
export DB_PASSWORD="sua-senha-local"

./mvnw spring-boot:run
```

A API fica disponível em `http://localhost:8080`. Em produção, use HTTPS e mantenha a chave em um gerenciador de segredos, compartilhada entre as instâncias que validam os mesmos tokens. Não gere uma chave nova a cada inicialização.

| Variável | Padrão / requisito |
| --- | --- |
| `JWT_SECRET` | Obrigatória; Base64 de pelo menos 32 bytes aleatórios |
| `JWT_TTL` | `15m`; aceita de `1s` a `24h` |
| `JWT_ISSUER` | `login-jwt` |
| `JWT_AUDIENCE` | `login-jwt-api` |
| `DB_URL` | `jdbc:mysql://localhost:3306/teste` |
| `DB_USERNAME` | `root` |
| `DB_PASSWORD` | Obrigatória |

A aplicação valida a configuração JWT ao iniciar. Arquivos `.env` não são carregados automaticamente. O projeto mantém `ddl-auto=update` para desenvolvimento; use migrações de schema ao preparar um ambiente de produção.

## Endpoints e permissões

| Método | Rota | Acesso |
| --- | --- | --- |
| POST | `/usuarios/cadastro` | Público; cria usuário com permissão `USUARIO` |
| POST | `/usuarios/login` | Público |
| GET | `/usuarios` | Administrador |
| GET | `/usuarios/{id}` | Próprio usuário ou administrador |
| PUT | `/usuarios/{id}` | Próprio usuário ou administrador |
| DELETE | `/usuarios/{id}` | Próprio usuário ou administrador; desativa a conta |
| PATCH | `/usuarios/senhas/{idUsuario}` | Próprio usuário ou administrador |
| PUT | `/usuarios/permissionar/{idUsuario}?permissao=ADMINISTRADOR` | Administrador |
| PUT | `/usuarios/ativar/{idUsuario}` | Administrador |

O primeiro administrador deve ser provisionado por um operador autorizado no banco, alterando a coluna `permissao` de uma conta verificada para `ADMINISTRADOR`. O cadastro público não permite escolher esse papel.

### Cadastro

```http
POST /usuarios/cadastro
Content-Type: application/json

{
  "nome": "Maria",
  "sobrenome": "Silva",
  "email": "maria@example.com",
  "senha": "uma-senha-forte",
  "telefone": "11999999999",
  "cpf": "12345678901"
}
```

### Login

```http
POST /usuarios/login
Content-Type: application/json

{
  "email": "maria@example.com",
  "senha": "uma-senha-forte"
}
```

A resposta mantém os campos `id`, `nome`, `sobrenome`, `email`, `token`, `status` e `permissao`.

### Usar o token

```http
GET /usuarios/1
Authorization: Bearer <token-retornado-no-login>
```

Tokens ausentes, inválidos, adulterados ou expirados retornam `401` em rotas protegidas. Sem permissão para a operação, a resposta é `403`. Login com campos ausentes ou e-mail inválido retorna `400`.

## Migração da implementação antiga

- JJWT 0.11.x e o filtro/provider manual foram removidos. As dependências de segurança são gerenciadas pelo Spring Boot.
- A configuração usa `SecurityFilterChain` e a DSL lambda, sem os encadeamentos deprecados `.and()`.
- `jwt.validity` foi substituído por `jwt.ttl`. A implementação anterior multiplicava `3600000` por mil, gerando tokens com cerca de 41,7 dias de validade.
- O segredo JWT e a senha do banco saíram do código. Substitua os valores anteriormente versionados: removê-los do arquivo não os remove do histórico Git.
- Tokens antigos deixam de ser aceitos. Faça login novamente após a atualização.
- A listagem, alteração de permissões e reativação exigem administrador; operações por ID exigem o dono da conta ou administrador.
- Não há refresh token nem logout com revogação individual. Ao expirar, faça login novamente. Trocar a chave invalida todos os tokens. Trocar a senha não revoga tokens já emitidos; desativar a conta bloqueia seu uso enquanto ela estiver inativa.

## Testes e build

```powershell
.\mvnw.cmd clean verify
```

No Linux/macOS, use `./mvnw clean verify`. Os testes não precisam de MySQL nem de variáveis de ambiente: usam H2 e uma chave exclusiva de testes, fora do artefato de produção.

A suíte verifica cadastro/login, validade de 15 minutos, claims obrigatórios, assinatura adulterada, tokens sem assinatura, cabeçalhos malformados, contas desativadas/excluídas, permissões e acesso à própria conta. O JAR é gerado em `target/jwt-0.0.1-SNAPSHOT.jar`.

## Referências

- [Spring Security: OAuth2 Resource Server e JWT](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
- [Spring Security: JWTs próprios e JwtEncoder](https://docs.spring.io/spring-security/reference/servlet/oauth2/index.html)

