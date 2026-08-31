# Circuit Breaker Demo

Exemplo prático do **Circuit Breaker Pattern**: protege sua aplicação contra
falhas em serviços externos. O disjuntor monitora as chamadas e, ao detectar
falhas recorrentes, "abre o circuito", bloqueando novas chamadas por um
período — evitando sobrecarregar um serviço já com problemas e protegendo a
própria aplicação de ficar travada esperando respostas que não virão.

Implementação usa **[Resilience4j](https://resilience4j.readme.io/)**, a
biblioteca padrão de fato no ecossistema Spring Boot para circuit breakers —
não uma state machine manual. Estado e métricas reais expostos via Actuator.

## Arquitetura

```mermaid
flowchart LR
    client(["Cliente"]) -->|"GET /payments/charge"| controller["PaymentController\n(Serviço A)"]
    controller --> cb["PaymentClient\n@CircuitBreaker(externalPayment)"]
    cb -->|"chamada HTTP\n(se CLOSED ou HALF_OPEN)"| external["ExternalPaymentController\n(Serviço B simulado)"]
    cb -.->|"fallback instantâneo\n(se OPEN)"| result(["ChargeResult"])
    external --> result
    external -.->|"POST /external/mode"| mode[["OK | FAILING | SLOW"]]
```

`ExternalPaymentController` simula o Serviço B: seu comportamento (saudável,
falhando ou lento) é trocado em tempo real via `POST /external/mode`, sem
reiniciar a aplicação — assim dá pra forçar o circuito a abrir e fechar sob
demanda.

## Os 3 estados do circuito

```mermaid
stateDiagram-v2
    [*] --> CLOSED
    CLOSED --> OPEN: falhas atingem o limite\n(failureRateThreshold)
    OPEN --> HALF_OPEN: aguardou waitDurationInOpenState
    HALF_OPEN --> CLOSED: chamadas de teste OK
    HALF_OPEN --> OPEN: chamada de teste falha

    CLOSED: CLOSED (fechado)\nChamadas fluem normalmente\nFalhas são contadas
    OPEN: OPEN (aberto)\nChamadas bloqueadas de imediato\nFalha retornada sem chamar o serviço
    HALF_OPEN: HALF_OPEN (meio-aberto)\nPermite algumas chamadas de teste\nSucesso fecha, falha reabre
```

## Endpoints

| Endpoint | Descrição |
|---|---|
| `GET /payments/charge` | Serviço A: chama o Serviço B protegido pelo circuit breaker |
| `GET /payments/circuit-state` | Estado atual do circuito (`CLOSED`, `OPEN`, `HALF_OPEN`) |
| `GET /external/payments` | Serviço B simulado (chamado internamente pelo `PaymentClient`) |
| `POST /external/mode` | Troca o comportamento do Serviço B: `{"mode": "OK"\|"FAILING"\|"SLOW"}` |
| `GET /actuator/circuitbreakers` | Estado e configuração de todos os circuit breakers registrados |
| `GET /actuator/circuitbreakerevents` | Histórico de eventos (transições, chamadas, fallback) |

## Estrutura

```
app/
├── src/main/java/com/diovanimotta/circuitbreakerdemo/
│   ├── payment/    # Serviço A: controller + client protegido por @CircuitBreaker
│   └── external/   # Serviço B simulado: endpoint flaky com modo trocável em runtime
└── src/main/resources/application.yml   # config do resilience4j.circuitbreaker
scripts/
└── demo.sh   # roteiro automatizado que prova os 4 estados: CLOSED -> OPEN -> HALF_OPEN -> CLOSED
```

## Como rodar

```bash
docker compose up --build
```

## Rodando a demonstração completa

Com o app no ar, rode o script que percorre o ciclo inteiro do circuit
breaker:

```bash
./scripts/demo.sh
```

Ele faz, na ordem:

1. **Serviço saudável** (`mode=OK`): chamadas normais, circuito `CLOSED`.
2. **Serviço falhando** (`mode=FAILING`): falhas consecutivas atingem o
   limite configurado e o circuito abre (`OPEN`).
3. **Circuito aberto**: mesmo com o serviço voltando a `OK`, as chamadas
   continuam caindo direto no fallback — a prova de que, em `OPEN`, o
   Serviço B nem chega a ser chamado.
4. **Timeout**: aguarda o `waitDurationInOpenState` configurado (10s).
5. **Meio-aberto** (`HALF_OPEN`): libera chamadas de teste; como o serviço já
   está saudável, elas têm sucesso e o circuito fecha de novo (`CLOSED`).

## Testando manualmente

```bash
# forçar o Serviço B a falhar
curl -X POST localhost:8080/external/mode -H "Content-Type: application/json" -d '{"mode": "FAILING"}'

# chamar repetidas vezes até o circuito abrir
curl localhost:8080/payments/charge

# ver o estado atual
curl localhost:8080/payments/circuit-state

# ver estado e configuração completos via Actuator
curl localhost:8080/actuator/circuitbreakers
```

## Configuração (`application.yml`)

```yaml
resilience4j.circuitbreaker:
  instances:
    externalPayment:
      slidingWindowSize: 10              # últimas 10 chamadas avaliadas
      minimumNumberOfCalls: 5             # só avalia após 5 chamadas
      failureRateThreshold: 50            # abre com >= 50% de falhas
      waitDurationInOpenState: 10s        # tempo em OPEN antes de testar de novo
      permittedNumberOfCallsInHalfOpenState: 3
```

## Por que isso prova o Circuit Breaker Pattern

- **Falha rápida**: com o circuito `OPEN`, a resposta de erro é imediata —
  sem esperar timeout de rede, sem sobrecarregar um serviço já com problema.
- **Recuperação automática**: depois do `waitDurationInOpenState`, o próprio
  circuito testa se o serviço voltou, sem intervenção manual.
- **Observabilidade real**: estado e eventos expostos via Actuator
  (`/actuator/circuitbreakers`), prontos para virem métricas/alertas em
  produção.

---

Diovani Motta - Arquitetura, IA e Cloud
[in/diovanimotta](https://www.linkedin.com/in/diovanimotta)
