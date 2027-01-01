import logo from "./android/app/src/main/res/drawable-nodpi/payment_alert_logo.png";
import mb from "./android/app/src/main/res/drawable-nodpi/pa_bank_mb.png";
import vcb from "./android/app/src/main/res/drawable-nodpi/pa_bank_vcb.png";
import tcb from "./android/app/src/main/res/drawable-nodpi/pa_bank_tcb.png";
import bidv from "./android/app/src/main/res/drawable-nodpi/pa_bank_bidv.png";
import acb from "./android/app/src/main/res/drawable-nodpi/pa_bank_acb.png";

const bankLogos = new Map([["mbbank", mb], ["vietcombank", vcb], ["techcombank", tcb], ["bidv", bidv], ["acb", acb]]);

export { logo };
export function bankLogo(bankId: string) {
  return bankLogos.get(bankId);
}
