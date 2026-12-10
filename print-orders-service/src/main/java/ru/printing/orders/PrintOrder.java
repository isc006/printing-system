package ru.printing.orders;

record PrintOrder(long id, long clientId, String product, String paper, int copies, boolean ready) {}
