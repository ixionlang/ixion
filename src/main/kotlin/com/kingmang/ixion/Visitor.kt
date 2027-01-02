package com.kingmang.ixion

/** Combines expression and statement callbacks for passes that traverse an entire module. */
interface Visitor<R> : StatementVisitor<R>, ExprVisitor<R>
