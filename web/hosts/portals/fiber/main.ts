// FiberNet Customer Center: the Fiber team's own portal (the demo's baseline, SPEC-INC-10, 10e).
export {};
const app = document.querySelector<HTMLElement>('#app')!;

interface Alarm { specificProblem: string; perceivedSeverity: string; alarmRaisedTime: string; alarmClearedTime?: string }
interface Service { name: string; state: string; serviceCharacteristic: { name: string; value: unknown }[] }

function signIn(): void {
  app.innerHTML = `
    <header class="brand">FiberNet <small>Customer Center</small></header>
    <form class="card" aria-label="Sign in to FiberNet">
      <label>Email <input name="email" type="email" autocomplete="username" /></label>
      <label>Password <input name="password" type="password" autocomplete="current-password" /></label>
      <button type="submit">Sign in</button>
    </form>`;
  app.querySelector('form')!.addEventListener('submit', (event) => {
    event.preventDefault();
    void show('overview');
  });
}

async function show(section: 'overview' | 'outages' | 'support'): Promise<void> {
  app.innerHTML = `
    <header class="brand">FiberNet <small>Customer Center</small></header>
    <nav aria-label="FiberNet">
      <button data-go="overview">Overview</button><button data-go="outages">Outages</button><button data-go="support">Support</button>
    </nav>
    <section aria-label="${section}"><p>Loading...</p></section>`;
  app.querySelectorAll<HTMLButtonElement>('nav button').forEach((button) =>
    button.addEventListener('click', () => void show(button.dataset.go as 'overview' | 'outages' | 'support')));
  const body = app.querySelector('section')!;
  if (section === 'overview') {
    const services = (await (await fetch('/demo/fiber/service')).json()) as Service[];
    body.innerHTML = services.map((service) => `<h2>${service.name}</h2><p>Status: ${service.state}</p><ul>${service
      .serviceCharacteristic.map((each) => `<li>${each.name}: ${String(each.value)}</li>`).join('')}</ul>`).join('');
  } else if (section === 'outages') {
    const alarms = (await (await fetch('/demo/fiber/alarm')).json()) as Alarm[];
    body.innerHTML = `<h2>Outage history</h2><table aria-label="Outages"><tr><th>Problem</th><th>Started</th><th>Ended</th></tr>${alarms
      .map((alarm) => `<tr><td>${alarm.specificProblem}</td><td>${alarm.alarmRaisedTime}</td><td>${alarm.alarmClearedTime ?? 'ongoing'}</td></tr>`)
      .join('')}</table>`;
  } else {
    body.innerHTML = '<h2>Support</h2><p>Call 0800 000 000 or open a ticket.</p>';
  }
}

signIn();
