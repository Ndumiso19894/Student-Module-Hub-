"""Permanent incremental Google Drive renaming system for the UNISA module library.

The package is deliberately split so that *nothing* in it can touch Google Drive
directly.  Listing data is supplied as a JSON snapshot (produced by the Drive
connector), the engine produces a plan, and a separate, explicitly authorised
step applies that plan.  This makes dry runs trustworthy: a dry run cannot
modify Drive because the code path that would do so is not reachable from it.
"""

__version__ = "1.0.0"
