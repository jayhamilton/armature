// DeviceCare: the Device Management team's own portal (the demo's baseline, SPEC-INC-10, 10e).
export {};
const view = document.querySelector<HTMLElement>('#app')!;

interface Device { id: string; name: string; resourceStatus: string; resourceCharacteristic: { name: string; value: unknown }[] }

function welcome(): void {
  view.innerHTML = `
    <section class="welcome">
      <h1>DeviceCare</h1>
      <p>Manage the equipment at your sites.</p>
      <form aria-label="DeviceCare account">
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
  const devices = (await (await fetch('/demo/devices/resource')).json()) as Device[];
  view.innerHTML = `
    <div class="bar">DeviceCare <span>Devices</span></div>
    <ul class="devices" aria-label="Devices">${devices.map((device) =>
      `<li><button data-id="${device.id}">${device.name}</button> <em>${device.resourceStatus}</em></li>`).join('')}</ul>`;
  view.querySelectorAll<HTMLButtonElement>('.devices button').forEach((button) =>
    button.addEventListener('click', () => detail(devices.find((device) => device.id === button.dataset.id)!)));
}

function detail(device: Device): void {
  view.innerHTML = `
    <div class="bar">DeviceCare <span>${device.name}</span></div>
    <dl aria-label="${device.name}">${device.resourceCharacteristic.map((each) =>
      `<dt>${each.name}</dt><dd>${String(each.value)}</dd>`).join('')}</dl>
    <button id="back">All devices</button>`;
  view.querySelector('#back')!.addEventListener('click', () => void list());
}

welcome();
