package com.kingmang.ixion.exception

/** Reports alternatives left uncovered by a case expression. */
class MatchCoverageException : IxException(
    11,
    "The case expression for `{0}` is missing {1}.",
    "Cover the remaining alternatives or add a fallback pattern."
)
