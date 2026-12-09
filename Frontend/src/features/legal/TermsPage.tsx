import logoBorder from "../../assets/logo-borda-branca.svg";
import logo from "../../assets/logo.svg";
import "../../styles/legal.css";

/** Contato oficial do jogo, para dúvidas, denúncias e pedidos sobre dados. */
export const CONTACT_EMAIL = "contact@warzation.app";
/** Mesma data de AuthService.TERMS_VERSION no servidor: mudou o texto, mude as duas. */
export const TERMS_VERSION = "2026-12-09";
export const TERMS_PATH = "/termos";
export const MIN_AGE = 16;

export function isTermsPath(pathname: string): boolean {
  return pathname === TERMS_PATH || pathname === `${TERMS_PATH}/`;
}

const SECTIONS = [
  { id: "sobre", title: "1. O Warzation" },
  { id: "conta", title: "2. Sua conta" },
  { id: "regras", title: "3. Regras de conduta" },
  { id: "moderacao", title: "4. Moderação e punições" },
  { id: "conteudo", title: "5. O que você publica" },
  { id: "itens", title: "6. Dinheiro, diamantes e itens do jogo" },
  { id: "privacidade", title: "7. Privacidade e dados pessoais" },
  { id: "disponibilidade", title: "8. Disponibilidade e mudanças no jogo" },
  { id: "alteracoes", title: "9. Alterações destes termos" },
  { id: "contato", title: "10. Contato" },
];

const mail = (
  <a href={`mailto:${CONTACT_EMAIL}`} className="legal-mail">
    {CONTACT_EMAIL}
  </a>
);

/**
 * Termos de uso, regras de conduta e política de privacidade numa página
 * só, aberta sem login em /termos. Quem cria conta aceita esta versão.
 */
export function TermsPage() {
  const updated = new Date(`${TERMS_VERSION}T12:00:00Z`).toLocaleDateString("pt-BR");
  return (
    <main className="legal">
      <header className="legal-head">
        <a href="/" aria-label="Voltar ao Warzation">
          <img className="legal-logo legal-logo-dark" src={logoBorder} alt="" width={56} height={56} />
          <img className="legal-logo legal-logo-light" src={logo} alt="" width={56} height={56} />
        </a>
        <div>
          <h1>Termos e regras do Warzation</h1>
          <p className="legal-meta">Última atualização: {updated}</p>
        </div>
      </header>

      <p className="legal-lead">
        Ao criar uma conta ou jogar o Warzation, você concorda com estes termos, com as regras de conduta e com a forma
        como tratamos os seus dados, descritas abaixo. Se não concordar, não use o jogo.
      </p>

      <nav className="legal-toc" aria-label="Seções">
        <ol>
          {SECTIONS.map((section) => (
            <li key={section.id}>
              <a href={`#${section.id}`}>{section.title}</a>
            </li>
          ))}
        </ol>
      </nav>

      <section id="sobre" aria-labelledby="t-sobre">
        <h2 id="t-sobre">1. O Warzation</h2>
        <p>
          O Warzation é um jogo gratuito de estratégia política e econômica, jogado no navegador em www.warzation.app.
          Ele é desenvolvido e mantido por um desenvolvedor independente, a quem estes termos chamam de “nós”.
        </p>
        <p>
          O mapa usa estados e municípios reais do Brasil apenas como cenário. Países, governos, partidos, eleições e
          guerras do jogo são fictícios e não têm relação com governos, partidos ou pessoas reais. O jogo não é afiliado
          a nenhum órgão público ou organização política.
        </p>
        <p>O jogo está em desenvolvimento ativo: regras, valores e recursos mudam com frequência.</p>
      </section>

      <section id="conta" aria-labelledby="t-conta">
        <h2 id="t-conta">2. Sua conta</h2>
        <ul>
          <li>
            Para jogar, você precisa ter pelo menos <strong>{MIN_AGE} anos</strong>. Se tiver menos de 18, jogue com o
            conhecimento dos seus pais ou responsáveis.
          </li>
          <li>
            <strong>Cada pessoa pode ter uma única conta.</strong> Contas extras, de qualquer pessoa ou usadas por mais
            de uma pessoa, são proibidas.
          </li>
          <li>
            Você é responsável pela sua senha e por tudo o que acontece na sua conta. Não compartilhe o acesso com
            ninguém.
          </li>
          <li>
            O nome de usuário não pode ser ofensivo, imitar outro jogador, nem se passar por pessoa real, autoridade ou
            pela equipe do jogo.
          </li>
          <li>Os dados do cadastro precisam ser verdadeiros, em especial o e-mail, usado para recuperar a conta.</li>
        </ul>
      </section>

      <section id="regras" aria-labelledby="t-regras">
        <h2 id="t-regras">3. Regras de conduta</h2>
        <p>
          Disputa, alianças, traições e guerras fazem parte do jogo. O que não faz parte, e é proibido dentro e fora
          dele, é:
        </p>
        <ul>
          <li>
            <strong>Multicontas:</strong> ter, usar ou controlar mais de uma conta, inclusive para votar, transferir
            dinheiro, negociar no mercado ou dar lances em leilões a seu favor.
          </li>
          <li>
            <strong>Comércio com dinheiro real:</strong> comprar, vender ou trocar contas, dinheiro do jogo, diamantes,
            recursos, fábricas, cargos ou votos por dinheiro de verdade, Pix, cartões, itens de outros jogos ou qualquer
            outro valor fora do Warzation.
          </li>
          <li>
            <strong>Explorar falhas:</strong> usar de propósito um erro do jogo para ganhar vantagem. Quem encontrar um
            erro deve avisar pelo contato abaixo, sem divulgar como explorá-lo.
          </li>
          <li>
            <strong>Automação:</strong> usar robôs, scripts, macros ou programas que joguem por você ou acessem o
            servidor fora do site. O trabalho automático oferecido pelo próprio jogo é permitido.
          </li>
          <li>
            <strong>Ataques ao jogo:</strong> tentar invadir contas ou o servidor, sobrecarregá-lo ou contornar
            limites e punições.
          </li>
          <li>
            <strong>Ofensas e discriminação:</strong> discurso de ódio, racismo, xenofobia (inclusive regional),
            homofobia, machismo ou qualquer preconceito; assédio, ameaças e perseguição a outros jogadores.
          </li>
          <li>
            <strong>Conteúdo impróprio:</strong> conteúdo sexual, violência explícita, apologia a crimes ou a violência
            real, golpes e links maliciosos, em qualquer lugar do jogo (chat, jornal, biografia, nomes e imagens).
          </li>
          <li>
            <strong>Dados de terceiros:</strong> expor informações pessoais de outras pessoas, como nome real,
            endereço, telefone ou fotos, sem autorização.
          </li>
          <li>
            <strong>Spam:</strong> mensagens repetidas, propaganda de produtos ou serviços e divulgação de outros jogos.
          </li>
        </ul>
      </section>

      <section id="moderacao" aria-labelledby="t-moderacao">
        <h2 id="t-moderacao">4. Moderação e punições</h2>
        <p>
          A equipe do jogo pode, conforme a gravidade e a repetição, aplicar: advertência; remoção de mensagens,
          artigos, nomes ou imagens; retirada de dinheiro, diamantes, recursos ou fábricas obtidos de forma irregular;
          remoção de cargos; expulsão do mundo; e banimento temporário ou definitivo da conta. Em casos de multicontas,
          todas as contas envolvidas podem ser punidas.
        </p>
        <p>
          A decisão leva em conta os registros do jogo. Se você discordar de uma punição, escreva para {mail} explicando
          o caso; a resposta pode levar alguns dias.
        </p>
      </section>

      <section id="conteudo" aria-labelledby="t-conteudo">
        <h2 id="t-conteudo">5. O que você publica</h2>
        <p>
          Você é responsável por tudo o que publica no jogo: mensagens, artigos, biografia, foto de perfil, nomes e
          ícones de fábricas. Publique apenas o que é seu ou o que você tem direito de usar.
        </p>
        <p>
          Ao publicar, você permite que o conteúdo seja exibido no jogo para os outros jogadores, pelo tempo em que
          estiver publicado. Podemos remover qualquer conteúdo que viole estas regras, sem aviso prévio.
        </p>
      </section>

      <section id="itens" aria-labelledby="t-itens">
        <h2 id="t-itens">6. Dinheiro, diamantes e itens do jogo</h2>
        <p>
          Dinheiro, diamantes, recursos, fábricas, cargos e qualquer outro item do jogo são virtuais, não têm valor
          monetário e não podem ser trocados por dinheiro real. Eles não são propriedade do jogador: são parte do jogo
          e podem ser ajustados, corrigidos ou zerados, por exemplo para corrigir um erro, equilibrar a economia ou
          iniciar um novo mundo. Hoje o Warzation não vende nada.
        </p>
      </section>

      <section id="privacidade" aria-labelledby="t-privacidade">
        <h2 id="t-privacidade">7. Privacidade e dados pessoais</h2>
        <p>
          Tratamos os seus dados de acordo com a Lei Geral de Proteção de Dados (Lei nº 13.709/2018), apenas para
          fazer o jogo funcionar.
        </p>
        <h3>O que guardamos</h3>
        <ul>
          <li>Cadastro: nome de usuário, e-mail e senha (guardada de forma cifrada; ninguém consegue lê-la).</li>
          <li>Perfil, se você preencher: foto, biografia e nome de usuário no Telegram.</li>
          <li>
            Jogo: suas ações e o histórico delas (trabalho, compras, votos, cargos, guerras), as mensagens do chat e os
            artigos do jornal.
          </li>
          <li>Data da criação da conta, do aceite destes termos e do último acesso.</li>
        </ul>
        <h3>Para que usamos</h3>
        <ul>
          <li>Criar e proteger a sua conta e permitir que você recupere o acesso.</li>
          <li>Rodar o jogo e mostrar a outros jogadores o que é público.</li>
          <li>Moderar, investigar denúncias e aplicar estas regras (por exemplo, identificar multicontas).</li>
          <li>Entender o uso do jogo de forma agregada, para melhorá-lo.</li>
        </ul>
        <h3>O que é público</h3>
        <p>
          Nome de usuário, foto, biografia, nível, cidadania, cargos, conquistas, artigos e o que você escreve nos chats
          ficam visíveis para outros jogadores. O seu e-mail não é mostrado a ninguém. O Telegram só é mostrado a quem
          você permitir.
        </p>
        <h3>Com quem compartilhamos</h3>
        <p>
          Não vendemos seus dados nem os usamos para publicidade. Eles ficam guardados em serviços de hospedagem e de
          banco de dados contratados para manter o jogo no ar, que podem ter servidores fora do Brasil. Só
          compartilharemos dados com autoridades quando a lei exigir.
        </p>
        <h3>Navegador</h3>
        <p>
          O jogo guarda no seu navegador apenas a sessão (para você continuar conectado), o tema escolhido e se você já
          viu o tutorial. Não usamos cookies de publicidade nem ferramentas de rastreamento.
        </p>
        <h3>Seus direitos</h3>
        <p>
          Você pode pedir acesso aos seus dados, correção ou a exclusão da conta escrevendo para {mail} a partir do
          e-mail cadastrado. Ao excluir a conta, apagamos seus dados pessoais; registros do jogo que envolvem outros
          jogadores (como votos e vendas já feitas) podem ser mantidos sem identificar você. Mantemos os dados enquanto
          a conta existir.
        </p>
      </section>

      <section id="disponibilidade" aria-labelledby="t-disponibilidade">
        <h2 id="t-disponibilidade">8. Disponibilidade e mudanças no jogo</h2>
        <p>
          O jogo é oferecido como está, sem garantia de funcionamento contínuo. Ele pode ficar fora do ar para
          manutenção, ter erros, mudar regras e valores, ter mundos encerrados ou reiniciados, ou ser descontinuado. Não
          nos responsabilizamos por perdas dentro do jogo causadas por essas situações.
        </p>
      </section>

      <section id="alteracoes" aria-labelledby="t-alteracoes">
        <h2 id="t-alteracoes">9. Alterações destes termos</h2>
        <p>
          Estes termos podem mudar. Quando houver mudança importante, avisaremos no jogo; a data de atualização no topo
          desta página indica a versão em vigor. Continuar jogando depois da mudança significa concordar com a nova
          versão.
        </p>
      </section>

      <section id="contato" aria-labelledby="t-contato">
        <h2 id="t-contato">10. Contato</h2>
        <p>Dúvidas, denúncias, erros encontrados, recursos contra punições e pedidos sobre seus dados: {mail}.</p>
      </section>

      <footer className="legal-foot">
        <a href="/">Voltar ao jogo</a>
      </footer>
    </main>
  );
}
