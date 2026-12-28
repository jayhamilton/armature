// Hosting Status: the Hosting team's own portal (the demo's baseline, SPEC-INC-10, 10e).
export {};
const app = document.querySelector<HTMLElement>('#app')!;

interface Incident { problem: string; severity: string; startedAt: string; resolvedAt?: string }
interface Site { name: string; state: string; health: string; pageSeconds: number; fastPagesPercent: number }

function signIn(): void {
  app.innerHTML = `
    <header class="brand">Hosting Status <small>Customer Center</small></header>
    <form class="card" aria-label="Sign in to Hosting Status">
      <label>Email <input name="email" type="email" autocomplete="username" /></label>
      <label>Password <input name="password" type="password" autocomplete="current-password" /></label>
      <button type="submit">Sign in</button>
    </form>`;
  app.querySelector('form')!.addEventListener('submit', (event) => {
    event.preventDefault();
    void show('overview');
  });
}

async function show(section: 'overview' | 'incidents' | 'support'): Promise<void> {
  app.innerHTML = `
    <header class="brand">Hosting Status <small>Customer Center</small></header>
    <nav aria-label="Hosting Status">
      <button data-go="overview">Overview</button><button data-go="incidents">Incidents</button><button data-go="support">Support</button>
    </nav>
    <section aria-label="${section}"><p>Loading...</p></section>`;
  app.querySelectorAll<HTMLButtonElement>('nav button').forEach((button) =>
    button.addEventListener('click', () => void show(button.dataset.go as 'overview' | 'incidents' | 'support')));
  const body = app.querySelector('section')!;
  if (section === 'overview') {
    const sites = (await (await fetch('/demo/hosting/site')).json()) as Site[];
    body.innerHTML = sites.map((site) => `<h2>${site.name}</h2><p>Status: ${site.state}</p><ul><li>Health: ${site.health}</li>
      <li>Page time: ${site.pageSeconds} s</li><li>Fast pages: ${site.fastPagesPercent}%</li></ul>`).join('');
  } else if (section === 'incidents') {
    const incidents = (await (await fetch('/demo/hosting/incident')).json()) as Incident[];
    body.innerHTML = `<h2>Incident history</h2><table aria-label="Incidents"><tr><th>Problem</th><th>Started</th><th>Ended</th></tr>${incidents
      .map((incident) => `<tr><td>${incident.problem}</td><td>${incident.startedAt}</td><td>${incident.resolvedAt ?? 'ongoing'}</td></tr>`)
      .join('')}</table>`;
  } else {
    body.innerHTML = '<h2>Support</h2><p>Call 0800 000 000 or open a ticket.</p>';
  }
}

signIn();
