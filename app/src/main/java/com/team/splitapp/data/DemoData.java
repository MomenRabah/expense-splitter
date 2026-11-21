package com.team.splitapp.data;

import com.team.splitapp.logic.BalanceCalculator;
import com.team.splitapp.model.Expense;
import com.team.splitapp.model.ExpenseShare;
import com.team.splitapp.model.Group;
import com.team.splitapp.model.Member;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Fills the database with the hand-check example from the report, for demos and testing.
 * Owner: Fadhlallah. Only reachable from the debug menu.
 *
 *   Ahmed pays 300 SAR dinner for Ahmed, Salam and Hassan.
 *   Salam pays 90 SAR coffee for Salam and Hassan.
 *   Expected: Hassan pays Ahmed 145, Salam pays Ahmed 55.
 *
 * Call from a background thread.
 */
public class DemoData {

    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    /** Creates the demo group and returns its id. */
    public static long insert(SplitRepository repository) {
        Group group = new Group();
        group.setName("Demo trip");
        group.setType("trip");
        group.setCurrency("SAR");
        long groupId = repository.getGroups().insert(group);

        long ahmed = addMember(repository, groupId, "Ahmed");
        long salam = addMember(repository, groupId, "Salam");
        long hassan = addMember(repository, groupId, "Hassan");

        long now = System.currentTimeMillis();

        ArrayList<Long> everyone = new ArrayList<>();
        everyone.add(ahmed);
        everyone.add(salam);
        everyone.add(hassan);
        addExpense(repository, groupId, ahmed, 30000, "Dinner", now - 2 * DAY_MS,
                everyone, 26.4321, 50.1040, "Al Khobar Corniche");

        ArrayList<Long> salamAndHassan = new ArrayList<>();
        salamAndHassan.add(salam);
        salamAndHassan.add(hassan);
        addExpense(repository, groupId, salam, 9000, "Coffee", now - DAY_MS,
                salamAndHassan, 26.3927, 50.1886, "Dammam");

        return groupId;
    }

    private static long addMember(SplitRepository repository, long groupId, String name) {
        Member member = new Member();
        member.setGroupId(groupId);
        member.setName(name);
        return repository.getMembers().insert(member);
    }

    private static void addExpense(SplitRepository repository, long groupId, long payerId, long amount,
                                   String description, long date, ArrayList<Long> participants,
                                   double lat, double lng, String placeName) {
        Expense expense = new Expense();
        expense.setGroupId(groupId);
        expense.setPayerId(payerId);
        expense.setAmount(amount);
        expense.setDescription(description);
        expense.setDate(date);
        expense.setSplitMode(SplitContract.Expenses.SPLIT_EQUAL);
        expense.setHasLocation(true);
        expense.setLat(lat);
        expense.setLng(lng);
        expense.setPlaceName(placeName);

        HashMap<Long, Long> split = BalanceCalculator.splitEqually(amount, participants);
        ArrayList<ExpenseShare> shares = new ArrayList<>();
        for (int i = 0; i < participants.size(); i++) {
            ExpenseShare share = new ExpenseShare();
            share.setMemberId(participants.get(i));
            share.setShare(split.get(participants.get(i)));
            shares.add(share);
        }
        repository.getExpenses().insert(expense, shares);
    }
}
