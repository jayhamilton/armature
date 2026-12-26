// MyBill: the Billing team's own portal (the demo's baseline, SPEC-INC-10, 10e).
export {};
const page = document.querySelector<HTMLElement>('#app')!;

interface Money { value: number; unit: string }
interface Bill { id: string; billNo: string; taxExcludedAmount: Money; billingPeriod: { startDateTime: string } }
interface Charge { name: string; type: string; taxExcludedAmount: Money; bill: { id: string } }

const money = (amount: Money) => `${amount.unit} ${amount.value.toFixed(2)}`;

function signIn(): void {
  page.innerHTML = `
    <div class="frame">
      <h1>MyBill</h1>
      <form aria-label="Sign in to MyBill">
        <label>User ID<input name="user" /></label>
        <label>Password<input name="password" type="password" /></label>
        <button type="submit">Sign in securely</button>
      </form>
    </div>`;
  page.querySelector('form')!.addEventListener('submit', (event) => {
    event.preventDefault();
    home();
  });
}

function menu(current: string): string {
  return `<header><h1>MyBill</h1><nav aria-label="MyBill">${['Home', 'Statements', 'Payments'].map((item) =>
    `<button ${item === current ? 'aria-current="page"' : ''}>${item}</button>`).join('')}</nav></header>`;
}

function wire(): void {
  page.querySelectorAll<HTMLButtonElement>('nav button').forEach((button) => button.addEventListener('click', () => {
    if (button.textContent === 'Statements') void statements();
    else if (button.textContent === 'Home') home();
    else payments();
  }));
}

function home(): void {
  page.innerHTML = `${menu('Home')}<main><p>Welcome back. Your latest statement is ready under Statements.</p></main>`;
  wire();
}

function payments(): void {
  page.innerHTML = `${menu('Payments')}<main><p>Autopay is on.</p></main>`;
  wire();
}

async function statements(): Promise<void> {
  const bills = (await (await fetch('/demo/billing/customerBill')).json()) as Bill[];
  page.innerHTML = `${menu('Statements')}<main><h2>Statements</h2><ul aria-label="Statements">${bills.map((bill) =>
    `<li><button data-id="${bill.id}">Statement ${bill.billNo}</button> ${money(bill.taxExcludedAmount)}</li>`).join('')}</ul></main>`;
  wire();
  page.querySelectorAll<HTMLButtonElement>('main button').forEach((button) =>
    button.addEventListener('click', () => void statement(bills.find((bill) => bill.id === button.dataset.id)!)));
}

async function statement(bill: Bill): Promise<void> {
  const charges = ((await (await fetch('/demo/billing/appliedCustomerBillingRate')).json()) as Charge[])
    .filter((charge) => charge.bill.id === bill.id);
  page.innerHTML = `${menu('Statements')}<main><h2>Statement ${bill.billNo}</h2>
    <table aria-label="Charges"><tr><th>Charge</th><th>Kind</th><th>Amount</th></tr>${charges.map((charge) =>
      `<tr><td>${charge.name}</td><td>${charge.type}</td><td>${money(charge.taxExcludedAmount)}</td></tr>`).join('')}
    <tr><th colspan="2">Total</th><th>${money(bill.taxExcludedAmount)}</th></tr></table></main>`;
  wire();
}

signIn();
