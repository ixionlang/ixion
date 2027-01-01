package com.kingmang.ixion.exception

class MatchCoverageException : IxException(
    11,
    "The case expression for `{0}` is missing {1}.",
    "Cover the remaining alternatives or add a fallback pattern."
)
