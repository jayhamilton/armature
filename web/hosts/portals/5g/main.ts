// 5G Business Hub: the 5G team's own portal (the demo's baseline, SPEC-INC-10, 10e).
export {};
const root = document.querySelector<HTMLElement>('#app')!;

interface Usage { usageDate: string; usageCharacteristic: { name: string; value: number }[] }
interface Line { name: string; state: string }

const tabs = ['Lines', 'Usage', 'Plans'] as const;
type Tab = (typeof tabs)[number];

function login(): void {
  root.innerHTML = `
    <div class="login">
      <h1>5G Business Hub</h1>
      <form aria-label="Log in to 5G Business Hub">
        <input aria-label="Username" name="user" placeholder="Username" />
        <input aria-label="Password" name="pass" type="password" placeholder="Password" />
        <button type="submit">Log in</button>
      </form>
    </div>`;
  root.querySelector('form')!.addEventListener('submit', (event) => {
    event.preventDefault();
    void open('Lines');
  });
}

async function open(tab: Tab): Promise<void> {
  root.innerHTML = `
    <aside><h1>5G Hub</h1>${tabs.map((each) => `<a href="#" role="tab" aria-selected="${each === tab}">${each}</a>`).join('')}</aside>
    <div class="content" role="tabpanel" aria-label="${tab}">Loading...</div>`;
  root.querySelectorAll<HTMLAnchorElement>('aside a').forEach((link) => link.addEventListener('click', (event) => {
    event.preventDefault();
    void open(link.textContent as Tab);
  }));
  const content = root.querySelector('.content')!;
  if (tab === 'Lines') {
    const lines = (await (await fetch('/demo/5g/service')).json()) as Line[];
    content.innerHTML = lines.map((line) => `<div class="tile">${line.name}<br /><b>${line.state}</b></div>`).join('');
  } else if (tab === 'Usage') {
    const usage = (await (await fetch('/demo/5g/usage')).json()) as Usage[];
    content.innerHTML = `<h2>Daily data (GB)</h2><table aria-label="Daily data"><tr><th>Day</th><th>GB</th></tr>${usage
      .map((day) => `<tr><td>${day.usageDate}</td><td>${day.usageCharacteristic[0]?.value ?? 0}</td></tr>`).join('')}</table>`;
  } else {
    content.innerHTML = '<h2>Your plan</h2><p>Failover line, 5 GB a month included; extra data is charged per GB.</p>';
  }
}

login();
