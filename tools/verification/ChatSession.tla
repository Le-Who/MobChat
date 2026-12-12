----------------------------- MODULE ChatSession -----------------------------
EXTENDS Naturals, FiniteSets
CONSTANT Limit
VARIABLES open, current, owner, issued, context, waiting, queued, unsettled, staleEffect
vars == <<open, current, owner, issued, context, waiting, queued, unsettled, staleEffect>>

Init ==
    /\ open = TRUE /\ current = TRUE
    /\ owner = 0 /\ issued = 0
    /\ context = {} /\ waiting = {} /\ queued = {}
    /\ unsettled = {} /\ staleEffect = FALSE

Begin ==
    /\ open /\ current /\ issued < Limit
    /\ owner \notin context
    /\ issued' = issued + 1
    /\ owner' = issued'
    /\ context' = context \cup {issued'}
    /\ waiting' = waiting \cup {issued'}
    /\ unsettled' = (unsettled \ ({owner} \ context)) \cup {issued'}
    /\ UNCHANGED <<open, current, queued, staleEffect>>

LoseContext ==
    /\ current /\ owner \in context
    /\ context' = context \ {owner}
    /\ UNCHANGED <<open, current, owner, issued, waiting, queued, unsettled, staleEffect>>

RestoreContext ==
    /\ current /\ owner # 0 /\ owner \notin context
    /\ context' = context \cup {owner}
    /\ UNCHANGED <<open, current, owner, issued, waiting, queued, unsettled, staleEffect>>

ReplaceState ==
    /\ open /\ current
    /\ current' = FALSE
    /\ UNCHANGED <<open, owner, issued, context, waiting, queued, unsettled, staleEffect>>

Cancel ==
    /\ owner # 0
    /\ owner' = 0
    /\ unsettled' = unsettled \ {owner}
    /\ UNCHANGED <<open, current, issued, context, waiting, queued, staleEffect>>

Close ==
    /\ open
    /\ open' = FALSE
    /\ owner' = 0
    /\ unsettled' = unsettled \ {owner}
    /\ UNCHANGED <<current, issued, context, waiting, queued, staleEffect>>

Arrive ==
    \E t \in waiting :
        /\ waiting' = waiting \ {t}
        /\ queued' = queued \cup {t}
        /\ UNCHANGED <<open, current, owner, issued, context, unsettled, staleEffect>>

Drain ==
    \E t \in queued :
        LET apply == owner = t /\ open /\ current /\ t \in context
            legitimate == t \in unsettled /\ open /\ current /\ t \in context
        IN  /\ staleEffect' = (staleEffect \/ (apply /\ ~legitimate))
            /\ owner' = IF owner = t THEN 0 ELSE owner
            /\ unsettled' = unsettled \ {t}
            /\ queued' = queued \ {t}
            /\ UNCHANGED <<open, current, issued, context, waiting>>

Done == ~open /\ queued = {} /\ waiting = {} /\ UNCHANGED vars

Next == Begin \/ LoseContext \/ RestoreContext \/ ReplaceState \/ Cancel \/ Close \/ Arrive \/ Drain \/ Done

SingleOwner == Cardinality(unsettled) <= 1
OwnershipAgrees == unsettled = IF owner = 0 THEN {} ELSE {owner}
ClosedReleases == open \/ owner = 0
NoStaleEffect == ~staleEffect
=============================================================================
