// Traffic Insights: the Traffic team's own portal (the demo's baseline, SPEC-INC-10, 10e).
export {};
const root = document.querySelector<HTMLElement>('#app')!;

interface Day { date: string; visitorsThousands: number }
interface Site { name: string; state: string }

const tabs = ['Sites', 'Visitors', 'Plans'] as const;
type Tab = (typeof tabs)[number];

function login(): void {
  root.innerHTML = `
    <div class="login">
      <h1>Traffic Insights</h1>
      <form aria-label="Log in to Traffic Insights">
        <input aria-label="Username" name="user" placeholder="Username" />
        <input aria-label="Password" name="pass" type="password" placeholder="Password" />
        <button type="submit">Log in</button>
      </form>
    </div>`;
  root.querySelector('form')!.addEventListener('submit', (event) => {
    event.preventDefault();
    void open('Sites');
  });
}

async function open(tab: Tab): Promise<void> {
  root.innerHTML = `
    <aside><h1>Traffic Insights</h1>${tabs.map((each) => `<a href="#" role="tab" aria-selected="${each === tab}">${each}</a>`).join('')}</aside>
    <div class="content" role="tabpanel" aria-label="${tab}">Loading...</div>`;
  root.querySelectorAll<HTMLAnchorElement>('aside a').forEach((link) => link.addEventListener('click', (event) => {
    event.preventDefault();
    void open(link.textContent as Tab);
  }));
  const content = root.querySelector('.content')!;
  if (tab === 'Sites') {
    const sites = (await (await fetch('/demo/traffic/site')).json()) as Site[];
    content.innerHTML = sites.map((site) => `<div class="tile">${site.name}<br /><b>${site.state}</b></div>`).join('');
  } else if (tab === 'Visitors') {
    const days = (await (await fetch('/demo/traffic/day')).json()) as Day[];
    content.innerHTML = `<h2>Visitors by day (thousands)</h2><table aria-label="Visitors by day"><tr><th>Day</th><th>Thousands</th></tr>${days
      .map((day) => `<tr><td>${day.date}</td><td>${day.visitorsThousands}</td></tr>`).join('')}</table>`;
  } else {
    content.innerHTML = '<h2>Your plan</h2><p>One site, with reports by day.</p>';
  }
}

login();
