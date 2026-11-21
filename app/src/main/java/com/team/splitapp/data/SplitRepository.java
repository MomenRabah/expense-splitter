package com.team.splitapp.data;

import android.content.Context;

import com.team.splitapp.logic.BalanceCalculator;
import com.team.splitapp.logic.DebtSimplifier;
import com.team.splitapp.logic.Transfer;
import com.team.splitapp.model.Expense;
import com.team.splitapp.model.ExpenseShare;
import com.team.splitapp.model.Member;
import com.team.splitapp.model.Settlement;

import java.util.ArrayList;

/**
 * The one place screens get data from. Owner: Fadhlallah.
 *
 * Every method talks to the database, so call it from a background thread:
 *
 *   AppExecutors.runInBackground(new Runnable() {
 *       public void run() {
 *           final ArrayList&lt;Member&gt; members = repository.getMembers().getByGroup(groupId);
 *           AppExecutors.runOnMainThread(new Runnable() {
 *               public void run() { showMembers(members); }
 *           });
 *       }
 *   });
 */
public class SplitRepository {

    private static SplitRepository instance;

    private GroupDao groupDao;
    private MemberDao memberDao;
    private ExpenseDao expenseDao;
    private SettlementDao settlementDao;

    public static synchronized SplitRepository getInstance(Context context) {
        if (instance == null) {
            instance = new SplitRepository(SplitDbHelper.getInstance(context));
        }
        return instance;
    }

    private SplitRepository(SplitDbHelper dbHelper) {
        groupDao = new GroupDao(dbHelper);
        memberDao = new MemberDao(dbHelper);
        expenseDao = new ExpenseDao(dbHelper);
        settlementDao = new SettlementDao(dbHelper);
    }

    public GroupDao getGroups() {
        return groupDao;
    }

    public MemberDao getMembers() {
        return memberDao;
    }

    public ExpenseDao getExpenses() {
        return expenseDao;
    }

    public SettlementDao getSettlements() {
        return settlementDao;
    }

    /**
     * Balance of every member of the group:
     * paid - share + payments sent - payments received (paid settlements only).
     */
    public BalanceCalculator computeBalances(long groupId) {
        ArrayList<Member> members = memberDao.getByGroup(groupId);
        ArrayList<Long> memberIds = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            memberIds.add(members.get(i).getId());
        }

        BalanceCalculator calculator = new BalanceCalculator(memberIds);

        ArrayList<Expense> expenses = expenseDao.getByGroup(groupId);
        for (int i = 0; i < expenses.size(); i++) {
            calculator.addPaid(expenses.get(i).getPayerId(), expenses.get(i).getAmount());
        }

        ArrayList<ExpenseShare> shares = expenseDao.getSharesForGroup(groupId);
        for (int i = 0; i < shares.size(); i++) {
            calculator.addShare(shares.get(i).getMemberId(), shares.get(i).getShare());
        }

        ArrayList<Settlement> payments = settlementDao.getPaid(groupId);
        for (int i = 0; i < payments.size(); i++) {
            Settlement s = payments.get(i);
            calculator.addSettlement(s.getFromMember(), s.getToMember(), s.getAmount());
        }
        return calculator;
    }

    /** The fewest payments that settle everyone in the group. */
    public ArrayList<Transfer> computeTransfers(long groupId) {
        BalanceCalculator calculator = computeBalances(groupId);
        return DebtSimplifier.simplify(calculator.getMemberIds(), calculator.getBalances());
    }
}
