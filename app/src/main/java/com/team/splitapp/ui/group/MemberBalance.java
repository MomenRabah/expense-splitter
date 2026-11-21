package com.team.splitapp.ui.group;

/** One row of the Balances tab: a member's name and balance in halalas. Owner: Abdullah. */
public class MemberBalance {

    private String name;
    private long balance;

    public MemberBalance(String name, long balance) {
        this.name = name;
        this.balance = balance;
    }

    public String getName() {
        return name;
    }

    public long getBalance() {
        return balance;
    }
}
