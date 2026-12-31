package dev.minifactory.expensetrackers.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Recognises bank debit messages. */
public final class SmsParser {
    /** Far longer than any bank alert; bounds the work done on odd input. */
    private static final int MAX_LENGTH = 2000;
    /** Furthest an amount may be from the debit verb it belongs to. */
    private static final int MAX_GAP = 80;
    private static final int MAX_MERCHANT = 60;

    private static final Pattern SPACES = Pattern.compile("[\\s\\u00A0\\u2007\\u202F]+");
    private static final Pattern RUPEE = regex(
            "(?<![a-z])(?:rs(?![a-z])\\.?|inr(?![a-z])\\.?|\u20B9) ?:? ?(?=\\d)");
    private static final Pattern ABBREVIATION = regex("\\b(no|a/c|ac|acct|amt)\\.");
    /** "Rs 4,150 (USD 50)": the bank has already converted it, so the rupees are what counts. */
    private static final Pattern CONVERTED = regex(
            "(\u20B9\\d[\\d,.]*) ?\\( ?(?:[a-z]{3}|[$\u20AC\u00A3\u00A5]) ?\\d[\\d,.]* ?\\)");
    /** Headings that stand for the verb. */
    private static final Pattern DEBIT_ALERT = regex("\\bdebit alert ?[!:.\\-]* ?(?=\u20B9\\d)");
    private static final Pattern MONEY_TRANSFER = regex("\\bmoney transfer ?[:\\-]? ?"
            + "(?=\u20B9[\\d,.]+ from (?:your )?(?:[a-z]+ ){0,3}?(?:a/c|acct|account|ac)\\b)");
    /** "Dr" meaning debited: only between a rupee amount and "from" an account, never the title. */
    private static final Pattern DR_MARKER = regex(
            "(\u20B9\\d+(?:,\\d+)*(?:\\.\\d+)?) ?dr(?![a-z])\\.? ?"
                    // The account number may be joined on, as in "A/CXX1234".
                    + "(?=from (?:your )?(?:a/c|acct|account|ac)(?![a-wyz]))");

    // Advice appended to genuine alerts, removed before the message is judged.
    private static final Pattern NOT_YOU = regex(
            "\\b(?:not you\\b|not u(?= ?\\?)|if not\\b|if (?:this |it )?(?:was|is) not\\b"
                    // "Not approved by you? Call ...", without the "if".
                    + "|not (?:approved|authori[sz]ed|done|made) by (?:you|u)"
                    + "(?= ?\\?|,? (?:please )?(?:call|report|block|sms|contact)\\b)"
                    + "|if you (?:have )?(?:did|do|not|didn't)\\b).*");
    private static final Pattern WARNING = regex(
            "\\b(?:(?:never|do not|don't|dont) (?:share|disclose|reveal)"
                    + "|(?:bank|we) (?:never|will never|does not|do not) (?:ask|call)s?)\\b"
                    + "[^.!?;]*");
    private static final Pattern CONDITION = regex("\\bif\\b[^.!?;]*");
    /** "SBI never asks for your OTP": the advice ends before any comma or dash leading to a debit. */
    private static final Pattern ADVICE = regex(
            "\\b(?:never|do not|don't|dont|does not|will not|won't)\\b(?: [a-z]+){0,3}?"
                    + " (?:ask|share|disclose|reveal|request|call for)s?\\b"
                    + "(?:(?!(?:,| -|- |[\u2013\u2014])[^.!?;,]*?(?:\u20B9\\d|\\b(?:debit|debited"
                    + "|spent|sent|withdrawn|paid|deducted|charged|transferred|purchase)\\b))"
                    + "[^.!?;])*");
    private static final Pattern SECRET = regex("\\b(?:otp|pin|cvv|password|passcode|passkey"
            + "|(?:secure|security|authentication|authori[sz]ation|one[ -]time) code)s?\\b");
    private static final Pattern CLAUSE_END = regex("[.!?;,](?= |$)| -|- |[\u2013\u2014]");
    /** A 4 to 8 digit number that is not an amount or part of a date or longer token. */
    private static final Pattern CODE = regex(
            "(?<![\\w\u20B9.,/\\-])\\d{4,8}(?![\\w/]|[.,\\-]\\d)");

    private static final Pattern SENTENCE_END =
            Pattern.compile("(?<!\\b[A-Za-z])(?<!\\b(?i:mr|mrs|ms))[.!?;](?= |$)");

    private static final String FOREIGN_CODES =
            "(?:usd|eur|gbp|aed|sgd|aud|cad|jpy|chf|cny|hkd|thb|sar|qar|omr|kwd|bhd|nzd|zar"
                    + "|myr|lkr|npr)";
    /** "code is 123456": the number shows it is a code, unless it identifies a place. */
    private static final String NUMBERED_CODE =
            "(?<!\\b(?:merchant|mcc|branch|ref|reference|pin|postal|area|error"
                    // Card alerts may quote the bank's own "Auth code".
                    + "|auth|approval|store|terminal|biller|bank) )"
                    + "\\bcode(?: is\\b)?(?: ?[:=\\-])? ?\\d{4,8}(?![\\w/]|[.,\\-]\\d)";
    private static final String OTP_WORDING =
            NUMBERED_CODE + "|\\bpasskey\\b|\\botp\\b"
                    + "|\\bone[ -]time[ -]?(?:password|passcode|pin)\\b|\\bverification code\\b"
                    // Other names for such a code; a bare "code" is left to promotions.
                    + "|\\b(?:secure|security|authentication|authori[sz]ation|one[ -]time) code\\b"
                    // "123456 is your transaction code": the number is not an amount.
                    + "|(?<![\\w\u20B9.,/\\-])\\d{4,8} is (?:your|the|ur)(?: [^ .!?;,]+){0,3}?"
                    + " (?:code|pin|passcode|password)\\b";
    /** A one-time code given with its number, in either order; a mention alone is not enough. */
    private static final Pattern STATED_CODE = regex(
            NUMBERED_CODE
                    // Words may come between only as "OTP for ... is".
                    + "|(?:" + OTP_WORDING + ")(?:(?: for(?: [^ .!?;,]+){1,5}?)? is\\b)?"
                    + "(?: ?[:=\\-])? ?"
                    + "(?<![\\w\u20B9.,/])\\d{4,8}(?![\\w/]|[.,\\-]\\d)"
                    + "|(?<![\\w\u20B9.,/\\-])\\d{4,8} (?:is|as) (?:(?:your|the|ur) )?"
                    + "(?:" + OTP_WORDING + ")");
    /** Checked with the merchant left in: "at SHOP needs this OTP" must not hide it. */
    private static final Pattern OTP = regex(OTP_WORDING);
    /** Any of these rejects the whole message. */
    private static final Pattern REJECT = regex(
            OTP_WORDING
                    + "|\\b(?:failed|failure|declined|unsuccessful|reversed|reversal|rejected"
                    + "|cancelled|canceled|insufficient)\\b"
                    + "|\\bdenied\\b"
                    // A negation, up to two helper words or adverbs, then the outcome.
                    + "|(?:\\bnot|\\bcannot|\\bunable to|n['\u2019]t)"
                    + "(?: (?:be|been|get|yet|[a-z]+ly)){0,2}"
                    + " (?:process(?:ed)?|completed?|successful|succeed|go(?:ne)? through"
                    + "|approved)\\b"
                    + "|\\b(?:bounced|dishonou?red)\\b(?! (?:cheque|charges?)\\b)"
                    + "|\\bhas requested\\b|\\bis requesting\\b|\\bcollect request\\b"
                    + "|\\b" + FOREIGN_CODES + " ?\\.?\\d|\\d ?" + FOREIGN_CODES + "\\b"
                    + "|[$\u20AC\u00A3\u00A5] ?\\d"
                    // The money came back, whatever was debited.
                    + "|\\bcredited back\\b"
                    + "|\\breturned (?:back )?(?:to|into|in) (?:your|ur) (?:[a-z]+ ){0,3}?"
                    + "(?:a/c|acct|account|ac|card|wallet)(?![a-wyz])"
                    + "|\\breturned to source\\b"
                    // Someone asking for money; the bare word "request" is not enough.
                    + "|\\b(?:sent|raised|made|initiated|created) (?:you )?(?:an? )?(?:new )?"
                    + "(?:(?:payment|collect|money|upi) )*request\\b"
                    + "|\\bnew (?:(?:payment|collect|money|upi) )+request\\b"
                    + "|\\brequest (?:for|of) \u20B9[\\d,.]+ (?:has been|was|is) "
                    + "(?:raised|sent|made|initiated|created)\\b"
                    // The bill was just issued; the next sentence may quote its charges.
                    + "|\\b(?:we have|we've) (?:sent|generated|raised) (?:you )?(?:the|your) "
                    + "(?:e-?bill|bill|statement|invoice)\\b");
    /** A bill or instalment notice, where "charged" or "debited" is not yet a payment. */
    private static final Pattern BILL_NOTICE = regex(
            "\\b(?:e-?bill|bill|statement|invoice|emi)\\b(?: [^ ;]+){0,8}?"
                    + " (?:is|has been) (?:now )?(?:generated|raised|due)\\b"
                    + "|\\b(?:bill|statement|invoice) (?:generated|raised)\\b");
    private static final Pattern CHARGE_VERB = regex("^(?:debit|charged|deducted)");
    /** Promotional phrases; see withoutPromotions. */
    private static final Pattern PROMOTION = regex(
            "\u20B9\\d+(?:,\\d+)*(?:\\.\\d+)? off\\b|\\d ?% ?off\\b|\\bflat (?:\u20B9|rs\\b)"
                    + "|\\b(?:shop|buy|order) now\\b|\\buse code\\b|\\bcoupon|\\bdiscount"
                    + "|\\bon your (?:next )?purchase of\\b|\\bon orders\\b|\\bcustomers who spent\\b"
                    // Offers: "earn" but not "earned", and "Rs 2000 or more".
                    + "|\\bearn\\b"
                    + "|\u20B9\\d+(?:,\\d+)*(?:\\.\\d+)? or (?:more|above)\\b"
                    + "|\\bcashback on\\b"
                    + "|\\bget(?: [^ .!?;]+){0,3}? (?:cashback|points|rewards?|off|flat)\\b"
                    + "|\\bwin\\b|\\boffers?\\b|\\bis yours\\b|\\bwaived\\b|\\bt&cs?\\b"
                    + "|\\bclick (?:to|here)\\b|\\bmin(?:imum|\\.)? spend\\b"
                    + "|\\bup ?to (?:\u20B9|\\d+ ?%)"
                    + "|\\b(?:every|each) \u20B9\\d");
    /** An account or card with a masked or numeric identifier. */
    private static final Pattern ACCOUNT = regex(
            "\\b(?:a/c|acct|account|ac|card)(?: (?:no|number))?(?: ending(?: in| with)?)?"
                    + " ?[:\\-]? ?(?:[x*]+[ \\-]?\\d+|\\d{3,})");
    /** Up to two adverbs, as in "has been successfully received". */
    private static final String RECEIPT_ADVERBS =
            "(?:(?:[a-z]+ly|already|now|just|since) ){0,2}";
    /** Any of these rejects the sentence that holds the debit verb. */
    private static final Pattern NOT_A_SPEND = regex(
            "\\brefund"
                    + "|\\b(?:we(?:['\u2019]ve)?|is|was|were|been|being|has|have|payment) "
                    + RECEIPT_ADVERBS + "received\\b"
                    + "|\\breceived (?:your|the|ur) (?:[a-z]+ )?payment\\b"
                    + "|\\bthank(?:s| you) for (?:your|the|ur) (?:[a-z]+ )?payment\\b"
                    + "|\\breceipt of (?:your |the )?(?:payment\\b|\u20B9)"
                    + "|\\backnowledges? (?:the )?receipt\\b"
                    + "|\\b(?:sent|paid|transferred) (?:to )?you\\b|\\bto you\\b"
                    + "|\\bapply now\\b|\\bpre-?approved\\b"
                    // A running total, whose expenses were each reported already.
                    + "|\\btotal (?:amount |amt )?spen[td]\\b|\\bspent so far\\b"
                    + "|\\bspent\\b[^;!?]*\\b(?:this|last|past|previous) (?:\\d+ )?"
                    + "(?:day|week|month|quarter|year)s?\\b");
    /** A standing instruction being set up; the "debit of" it names comes later. */
    private static final Pattern MANDATE_SET_UP = regex(
            "\\b(?:e-?mandate|mandate|auto-?pay|standing instruction)\\b.*"
                    + "\\b(?:registered|created|set ?up|activated|modified)\\b"
                    + "|\\b(?:registered|created|set ?up|activated|modified)\\b.*"
                    + "\\b(?:e-?mandate|mandate|auto-?pay|standing instruction)\\b");

    /** After "sent": to the reader's email or phone, so it was a message, not money. */
    private static final Pattern SENT_TO_INBOX = regex(
            "^ (?:to|on|at) (?:your|ur) (?:[^ ]+ ){0,2}?"
                    + "(?:email|e-mail|mail|mobile|phone|inbox|address|whatsapp)\\b");
    /** Before "sent": a bill or statement is what was sent. */
    private static final Pattern BILL_WAS = regex(
            "(?<!\\b(?:for|towards) (?:(?:your|the|ur) )?)"
                    + "\\b(?:e-?bill|bill|statement|invoice)\\b(?! payment\\b)"
                    + "(?: [^ ;]+){0,8}? (?:is|was|has been) $");
    /** Money that was sent out and came back. */
    private static final Pattern RETURNED = regex(
            "\\b(?:is|was|has been|have been) returned\\b");

    private static final Pattern VERB = regex(
            "\\b(?:debited|spent|sent|withdrawn|paid|deducted|charged|transferred"
                    + "|debit of|^debit(?= ?\u20B9\\d)|purchase of|used(?= (?:for|at)\\b)"
                    + "|withdrawal of(?= ?\u20B9\\d)|txn(?: of)?(?= ?\u20B9\\d)"
                    + "|transaction number \\d+ for(?= ?\u20B9\\d))\\b");
    /** Verbs that are really nouns, so an offer can use them; they need an ACCOUNT. */
    private static final Pattern NOUN_VERB = regex(
            "^(?:(?:purchase|withdrawal|txn|transaction)\\b|debit$)");
    /** A "Txn" or withdrawal that is money coming in, or has yet to be taken. */
    private static final Pattern UNSETTLED = regex(
            "\\b(?:credited|received|deposited)\\b"
                    + "|\\b(?:will|shall) be (?:auto[ -]?)?(?:debited|deducted|charged|processed)\\b");
    private static final Pattern ATM_WITHDRAWAL = regex("\\batm (?:cash )?withdrawal of\\b");
    /** Words before a verb that show the debit has not happened. */
    private static final Pattern NOT_COMPLETED = regex(
            "\\b(?:will|shall|would|can|could|might|must|should|to|not|when|once|being|get"
                    // "12 May debited" is a date; "Rs 12 may be debited" is not.
                    + "|(?<!\\d(?:st|nd|rd|th)?[ -])may|may(?= (?:be|get|have|also|now|soon)\\b))"
                    + "(?: (?:be|get|have|been|being|also|now|soon|shortly|automatically))*"
                    + "(?: auto)?[ -]?$"
                    + "|\\b(?:upcoming|scheduled|forthcoming|due for)"
                    + "(?: (?:for|to|be|a|an|the|auto|atm|cash))*[ -]?$");
    /** Money arriving in the reader's own account; an explicit "debited" overrides it. */
    private static final Pattern INCOMING = regex(
            "\\b(?:(?:transferred|paid|sent|deposited) (?:in)?to your (?:[a-z]+ ){0,3}?"
                    + "(?:a/c|ac|acct|account|card|wallet)"
                    // "balance in your account" states a balance; nothing arrived.
                    + "|(?:into|(?<!\\bbal(?:ance)?(?:\\. ?| )"
                    // Up to three words; Java cannot size a counted group in a lookbehind.
                    + "(?:(?:available|left|remaining|is) )?(?:(?:available|left|remaining|is) )?"
                    + "(?:(?:available|left|remaining|is) )?)in)"
                    + " your (?:[a-z]+ ){0,3}?(?:a/c|ac|acct|account))\\b"
                    // Also "credited to your A/c"; the number may be joined on ("A/cXX1234").
                    + "|\\b(?:credited|added) (?:to|in|into) (?:your|ur) (?:[a-z]+ ){0,3}?"
                    + "(?:a/c|acct|account|ac|card|wallet)(?![a-wyz])"
                    // "paid by NAME ... credited to A/c": someone else paid. The account may be
                    // blanked as the merchant by now, so it is not required. A payment method
                    // after "by", or an account it came from, means the reader paid.
                    + "|\\b(?:sent|paid|transferred|deposited) by "
                    + "(?!(?:you|your|ur|upi|imps|neft|rtgs|card|debit|credit|cash|cheque|net ?banking)\\b)"
                    + "(?:(?! from )[^.;]){1,60}? credited (?:to|in|into)\\b");
    private static final String MONTH = "(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)";
    /** An amount with no currency marker, trusted only straight after "debited by/for/with". */
    private static final Pattern BARE_AMOUNT = regex(
            "\\bdebited (?:by|for|with) (\\d+(?:,\\d+)*(?:\\.\\d+)?)"
                    // Not part of a longer token, date or account number.
                    + "(?![a-z0-9_/*@%]|[.,:\\-][a-z0-9]| ?[x*]{2}"
                    + "| ?(?:(?:st|nd|rd|th) )?" + MONTH
                    + "[a-z]*\\b"
                    + "| ?" + FOREIGN_CODES + "\\b| ?[$\u20AC\u00A3\u00A5])");
    private static final Pattern CREDIT = regex("\\b(?:credited|received|deposited)\\b");

    private static final Pattern AMOUNT =
            Pattern.compile("\u20B9(\\d+(?:,\\d+)*(?:\\.\\d+)?)");
    private static final Pattern WORD_BREAK = Pattern.compile("[ :=()\\-]+");
    private static final Set<String> BALANCE_LABELS = words(
            "bal balance avlbal avbal limit lmt avl avbl available outstanding o/s due");
    private static final Set<String> FILLERS = words(
            "is of now in on for your the a/c ac acct account card as after this txn "
                    + "transaction amt amount total min minimum dt date");
    private static final Pattern TRAILING_BALANCE = regex(
            "^ (?:is )?(?:the |your )?(?:avl|avbl|available)\\b[^\u20B90-9]{0,15}(?:\\.|$)");

    /** After an amount that was due: it has been paid. */
    private static final Pattern NOW_PAID = regex(
            "^ (?:has been|was) (?:successfully )?(?:debited|deducted|paid)\\b");

    private static final Pattern VPA = regex(
            "\\bvpa[ :\\-]{0,3}([a-z0-9._\\-]+@[a-z0-9._\\-]*[a-z0-9])");
    /** Where a merchant name may start, in order of preference. */
    private static final Pattern[] MERCHANT_LEADS = {
        regex("\\bat "),
        // Not where a sentence starts, as in "To stop these alerts"; "Cr. to NAME" is no start.
        regex("(?:(?<=\\bcr\\. )|(?<!^|[.!?;] ))\\bto (?:vpa )?"),
        regex("\\btowards "), regex("\\binfo ?[:\\-] ?"),
        // Axis: "UPI/P2M/601234567890/SWIGGY" and "10:20:30 IST SWIGGY".
        regex("\\bupi/p2[am]/\\d+/"), regex("\\d:\\d\\d:\\d\\d ist "),
        // ICICI: "on 12-Jan-26 on Amazon Pay".
        regex("\\bon \\d{1,2}-[a-z]{3}-\\d{2,4} on ")
    };
    /** A customer-help sentence, whose address or number is never the merchant. */
    private static final Pattern HELP = regex(
            "\\b(?:query|queries|help|helpline|support|complaints?|disputes?|write (?:to|at)"
                    + "|call|visit)\\b");
    private static final Pattern MERCHANT_END = regex(
            " (?:on|via|ref|refno|upi|avl|avbl|available|bal|is|was|has|from|using|dated|for"
                    + "|with|by|thru|through|not|if|as|info|could|will|would|shall|did)\\b"
                    + "| (?:failed|failure|declined|reversed|unsuccessful|rejected|cancelled"
                    // "was not approved" and "has not been approved" already end at "was" or "has".
                    + "|canceled|insufficient|denied)\\b"
                    // Kept whole, so that REJECT still sees them.
                    + "| (?:couldn['\u2019]t|cannot|can not|can['\u2019]t|didn['\u2019]t"
                    + "|wasn['\u2019]t|hasn['\u2019]t|unable to|bounced)(?= |$)"
                    + "| credited back\\b| ?(?=\u20B9\\d)"
                    + "| returned (?:back )?(?:to|into|in) (?:your|ur|source)\\b"
                    + "| and (?=credited|debited)| ?[,;(!?|]|(?<!\\b(?:[a-z]|mr|mrs|ms))\\.(?= |$)| - ");
    /** Connector words left at the end of a name, as in "LIC premium of". */
    private static final Pattern DANGLING = regex("(?: (?:of|for|with|by))+$");
    private static final Pattern NOT_A_MERCHANT = regex(
            "^(?:(?:your|ur|you|block|report|dispute|know|check|avoid)\\b|source$"
                    // "unable to process": a verb, not a payee.
                    + "|process$"
                    // "up to 15% back": a rate, not a payee.
                    + "|\\d+ ?%(?: (?:back|off|on)\\b|$)"
                    + "|\\d{1,2}[:/\\-](?:\\d|" + MONTH + ")|\\d+$|\u20B9)");
    /** The "; NAME credited" form. */
    private static final Pattern PAYEE_CREDITED = regex(
            "; ?([a-z0-9][a-z0-9 .&'\\-]{0,58}?) credited\\b");

    private SmsParser() {
    }

    /** Returns the debit, or empty when the message is not an expense. */
    public static Optional<ParsedDebit> parse(String sender, String body, long sentAtMillis) {
        if (sender == null || body == null || body.length() > MAX_LENGTH || !hasLetter(sender)) {
            return Optional.empty();
        }
        String text = normalise(body);
        if (text == null) {
            return Optional.empty();
        }
        int[] merchant = findMerchant(text);
        // Judge the message with the merchant blanked, so that its name cannot exclude it.
        String judged = merchant == null ? text : blank(text, merchant[0], merchant[1]);
        if (OTP.matcher(text).find() || REJECT.matcher(judged).find()) {
            return Optional.empty();
        }
        String usable = withoutPromotions(text);
        if (!usable.equals(text)) {
            // The merchant must not come from a sentence that was dropped.
            text = usable;
            merchant = findMerchant(text);
            judged = merchant == null ? text : blank(text, merchant[0], merchant[1]);
        }
        long amount = findDebitAmount(judged, text);
        if (amount <= 0) {
            return Optional.empty();
        }
        String name = merchant != null ? text.substring(merchant[0], merchant[1])
                : ATM_WITHDRAWAL.matcher(text).find() ? "ATM" : "";
        return Optional.of(new ParsedDebit(amount, name, sentAtMillis));
    }

    /** Returns null if the advice to be cut off states a one-time code. */
    private static String normalise(String body) {
        String text = SPACES.matcher(body).replaceAll(" ").trim();
        text = RUPEE.matcher(text).replaceAll("\u20B9");
        text = ABBREVIATION.matcher(text).replaceAll("$1");
        text = CONVERTED.matcher(text).replaceAll("$1");
        text = DR_MARKER.matcher(text).replaceAll("$1 debited ");
        text = DEBIT_ALERT.matcher(text).replaceAll("Debit ");
        text = MONEY_TRANSFER.matcher(text).replaceAll("Transferred ");
        // Checked before the cut, after which no later step can see the code.
        Matcher notYou = NOT_YOU.matcher(text);
        while (notYou.find()) {
            if (STATED_CODE.matcher(notYou.group()).find()) {
                return null;
            }
        }
        text = NOT_YOU.matcher(text).replaceAll("");
        // Before WARNING, which would also take a debit joined on by a comma.
        text = withoutAdvice(text);
        text = WARNING.matcher(text).replaceAll("");
        return CONDITION.matcher(text).replaceAll("");
    }

    /** Removes security advice about OTPs and PINs, unless its clause carries a code. */
    private static String withoutAdvice(String text) {
        Matcher advice = ADVICE.matcher(text);
        StringBuilder out = new StringBuilder();
        int copied = 0;
        while (advice.find()) {
            if (!SECRET.matcher(advice.group()).find()) {
                continue;
            }
            int clause = 0;
            Matcher end = CLAUSE_END.matcher(text.substring(0, advice.start()));
            while (end.find()) {
                clause = end.end();
            }
            if (!CODE.matcher(text.substring(clause, advice.end())).find()) {
                out.append(text, copied, advice.start());
                copied = advice.end();
            }
        }
        return out.append(text.substring(copied)).toString();
    }

    /**
     * Returns the text unchanged if no sentence is promotional. Otherwise returns only the
     * sentences that are not promotional and that refer to an account or card.
     */
    private static String withoutPromotions(String text) {
        Matcher end = SENTENCE_END.matcher(text);
        StringBuilder kept = new StringBuilder();
        boolean promoted = false;
        int start = 0;
        while (start < text.length()) {
            int stop = end.find() ? end.end() : text.length();
            String sentence = text.substring(start, stop).trim();
            int[] merchant = searchMerchant(sentence);
            String judged = merchant == null
                    ? sentence : blank(sentence, merchant[0], merchant[1]);
            if (PROMOTION.matcher(judged).find()) {
                promoted = true;
            } else if (ACCOUNT.matcher(sentence).find()) {
                kept.append(sentence).append(' ');
            }
            start = stop;
        }
        return promoted ? kept.toString().trim() : text;
    }

    /**
     * Returns the amount of the first completed debit in paise, or 0 if there is none.
     * The original is the same text with the merchant left in.
     */
    private static long findDebitAmount(String text, String original) {
        Matcher end = SENTENCE_END.matcher(text);
        int start = 0;
        while (start < text.length()) {
            int stop = end.find() ? end.end() : text.length();
            long amount = debitInSentence(
                    text.substring(start, stop).trim(), original.substring(start, stop).trim());
            if (amount > 0) {
                return amount;
            }
            start = stop;
        }
        return 0;
    }

    private static long debitInSentence(String sentence, String original) {
        if (NOT_A_SPEND.matcher(sentence).find()) {
            return 0;
        }
        List<int[]> spans = new ArrayList<>();
        List<Long> values = new ArrayList<>();
        Matcher amounts = AMOUNT.matcher(sentence);
        while (amounts.find()) {
            if (isBalance(sentence, amounts.start(), amounts.end())) {
                continue;
            }
            try {
                values.add(Money.parseMinor(amounts.group(1)));
                spans.add(new int[] {amounts.start(), amounts.end()});
            } catch (IllegalArgumentException ignored) {
                // Zero, too precise or too large: not a usable amount.
            }
        }
        Matcher bare = BARE_AMOUNT.matcher(sentence);
        while (bare.find()) {
            try {
                values.add(Money.parseMinor(bare.group(1)));
                spans.add(new int[] {bare.start(1), bare.end(1)});
            } catch (IllegalArgumentException ignored) {
                // Zero, too precise or too large: not a usable amount.
            }
        }
        boolean incoming = INCOMING.matcher(sentence).find();
        Matcher verb = VERB.matcher(sentence);
        while (verb.find()) {
            String before = sentence.substring(Math.max(0, verb.start() - 40), verb.start());
            if (NOT_COMPLETED.matcher(before).find()) {
                continue;
            }
            if (CHARGE_VERB.matcher(verb.group()).find()
                    && BILL_NOTICE.matcher(sentence).find()) {
                continue;
            }
            if (verb.group().equalsIgnoreCase("debit of")
                    && MANDATE_SET_UP.matcher(sentence).find()) {
                continue;
            }
            if (NOUN_VERB.matcher(verb.group()).find() && !ACCOUNT.matcher(original).find()) {
                continue;
            }
            // "purchase of" keeps its earlier rules; the newer noun forms are stricter.
            if (NOUN_VERB.matcher(verb.group()).find()
                    && !verb.group().regionMatches(true, 0, "purchase", 0, 8)
                    && UNSETTLED.matcher(sentence).find()) {
                continue;
            }
            if (verb.group().equalsIgnoreCase("sent")
                    && (SENT_TO_INBOX.matcher(sentence.substring(verb.end())).find()
                            || BILL_WAS.matcher(sentence.substring(0, verb.start())).find())) {
                continue;
            }
            if (!verb.group().equalsIgnoreCase("debited") && RETURNED.matcher(sentence).find()) {
                continue;
            }
            // "Rs 5 credited ... sent by" is money coming in; an explicit "debited" is not.
            if (!verb.group().equalsIgnoreCase("debited")
                    && (incoming || CREDIT.matcher(sentence.substring(0, verb.start())).find())) {
                continue;
            }
            long best = 0;
            int bestGap = MAX_GAP + 1;
            for (int i = 0; i < spans.size(); i++) {
                boolean after = spans.get(i)[0] >= verb.end();
                int gap = after ? spans.get(i)[0] - verb.end() : verb.start() - spans.get(i)[1];
                if (gap >= 0 && (gap < bestGap || (after && gap == bestGap))) {
                    best = values.get(i);
                    bestGap = gap;
                }
            }
            if (best > 0) {
                return best;
            }
        }
        return 0;
    }

    /** True when the amount at [start, end) is a balance, limit or amount due. */
    private static boolean isBalance(String sentence, int start, int end) {
        String[] before = WORD_BREAK.split(
                sentence.substring(Math.max(0, start - 60), start).toLowerCase(java.util.Locale.ROOT));
        for (int i = before.length - 1; i >= 0; i--) {
            String word = before[i].endsWith(".")
                    ? before[i].substring(0, before[i].length() - 1) : before[i];
            // Only the last part of a dotted label matters, as in "Avl.Bal".
            if (BALANCE_LABELS.contains(word.substring(word.lastIndexOf('.') + 1))) {
                return !(word.equals("due") && NOW_PAID.matcher(sentence.substring(end)).find());
            }
            // Account numbers and dates may sit between a label and its amount.
            boolean number = word.matches("[x*]*[0-9].*|[x*]+[0-9]+") && word.indexOf('\u20B9') < 0;
            if (!word.isEmpty() && !number && !FILLERS.contains(word)) {
                break;
            }
        }
        return TRAILING_BALANCE.matcher(sentence.substring(end)).find();
    }

    /**
     * Returns the start and end of the merchant name, or null. The sentence holding the debit
     * is searched first; failing that, the whole text without its customer-help sentences.
     */
    private static int[] findMerchant(String text) {
        StringBuilder elsewhere = new StringBuilder(text);
        Matcher end = SENTENCE_END.matcher(text);
        boolean debitSeen = false;
        int start = 0;
        while (start < text.length()) {
            int stop = end.find() ? end.end() : text.length();
            String sentence = text.substring(start, stop);
            int[] merchant = searchMerchant(sentence);
            String judged = merchant == null
                    ? sentence : blank(sentence, merchant[0], merchant[1]);
            if (!debitSeen && debitInSentence(judged.trim(), sentence.trim()) > 0) {
                if (merchant != null) {
                    return new int[] {start + merchant[0], start + merchant[1]};
                }
                debitSeen = true;
            } else if (HELP.matcher(sentence).find()) {
                for (int i = start; i < stop; i++) {
                    elsewhere.setCharAt(i, ' ');
                }
            }
            start = stop;
        }
        // The whole text, so that "; NAME credited" can span a sentence end.
        return searchMerchant(elsewhere.toString());
    }

    /** Returns the first merchant name in the text by order of lead, or null. */
    private static int[] searchMerchant(String text) {
        Matcher vpa = VPA.matcher(text);
        if (vpa.find()) {
            return new int[] {vpa.start(1), vpa.end(1)};
        }
        for (Pattern lead : MERCHANT_LEADS) {
            Matcher m = lead.matcher(text);
            while (m.find()) {
                int from = m.end();
                // Look past the cap, so that a word straddling it still ends the name.
                String rest = text.substring(from, Math.min(text.length(), from + MAX_MERCHANT + 30));
                Matcher stop = MERCHANT_END.matcher(rest);
                int length = stop.find() ? stop.start() : rest.length();
                String name = rest.substring(0, Math.min(length, MAX_MERCHANT)).trim();
                name = DANGLING.matcher(name).replaceFirst("");
                if (!name.isEmpty() && !NOT_A_MERCHANT.matcher(name).find()) {
                    return new int[] {from, from + name.length()};
                }
            }
        }
        Matcher payee = PAYEE_CREDITED.matcher(text);
        return payee.find() ? new int[] {payee.start(1), payee.end(1)} : null;
    }

    private static String blank(String text, int start, int end) {
        StringBuilder out = new StringBuilder(text);
        for (int i = start; i < end; i++) {
            out.setCharAt(i, '_');
        }
        return out.toString();
    }

    private static boolean hasLetter(String sender) {
        for (int i = 0; i < sender.length(); i++) {
            if (Character.isLetter(sender.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    private static Pattern regex(String pattern) {
        return Pattern.compile(pattern, Pattern.CASE_INSENSITIVE);
    }

    private static Set<String> words(String list) {
        return new HashSet<>(Arrays.asList(list.split(" ")));
    }
}
