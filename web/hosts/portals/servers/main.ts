// Server Manager: the Servers team's own portal (the demo's baseline, SPEC-INC-10, 10e).
export {};
const view = document.querySelector<HTMLElement>('#app')!;

interface Server { id: string; name: string; role: string; scaling: string; state: string }

function welcome(): void {
  view.innerHTML = `
    <section class="welcome">
      <h1>Server Manager</h1>
      <p>Manage the servers behind your sites.</p>
      <form aria-label="Server Manager account">
        <p><label for="id">Account email</label><br /><input id="id" /></p>
        <p><label for="secret">Password</label><br /><input id="secret" type="password" /></p>
        <p><button type="submit">Continue</button></p>
      </form>
    </section>`;
  view.querySelector('form')!.addEventListener('submit', (event) => {
    event.preventDefault();
    void list();
  });
}

async function list(): Promise<void> {
  const servers = (await (await fetch('/demo/servers/server')).json()) as Server[];
  view.innerHTML = `
    <div class="bar">Server Manager <span>Servers</span></div>
    <ul class="servers" aria-label="Servers">${servers.map((server) =>
      `<li><button data-id="${server.id}">${server.name}</button> <em>${server.state}</em></li>`).join('')}</ul>`;
  view.querySelectorAll<HTMLButtonElement>('.servers button').forEach((button) =>
    button.addEventListener('click', () => detail(servers.find((server) => server.id === button.dataset.id)!)));
}

function detail(server: Server): void {
  view.innerHTML = `
    <div class="bar">Server Manager <span>${server.name}</span></div>
    <dl aria-label="${server.name}"><dt>Role</dt><dd>${server.role}</dd><dt>Scaling</dt><dd>${server.scaling}</dd>
      <dt>State</dt><dd>${server.state}</dd></dl>
    <button id="back">All servers</button>`;
  view.querySelector('#back')!.addEventListener('click', () => void list());
}

welcome();
