# automata-lab

Interactive DFA/NFA simulator with a Java backend. Built from the CS 212 Theory of Computation course book (MTI University).

Draw any DFA or NFA from a text description, run strings on it step by step, and apply the standard constructions from the book.

## Features

- Simulator with step-by-step play, trace table and the full computation tree for NFAs
- NFA to DFA (subset construction with ε-closure)
- DFA minimization
- Regular expression to NFA, stage by stage, then DFA and minimal DFA
- DFA/NFA to regular expression by GNFA state elimination, with an equivalence check
- Union, intersection, concatenation and star; equivalence check with a shortest counterexample
- Pattern DFAs over the whole keyboard (exact, contains, starts with, ends with)
- Chapter 1 tools: sets, relations and functions, graphs, strings and languages, Boolean logic, proofs
- Chapter 3: traffic-light FSM with next-state equations derived by Quine–McCluskey, and the automatic door controller

## Run

Requires JDK 17 or newer. No other dependencies.

- Windows: double-click `scripts/run.bat`
- Linux or macOS: `sh scripts/run.sh`

Then open http://localhost:8080

## Machine format

```
start: q1
accept: q2, q3
other: yes
q1 0,1 q2,q3
q2 ε q3
```

`other: yes` adds a symbol that stands for any key outside the alphabet. `ε` is the empty move.

## Layout

- `backend/src/toc` Java backend (finite automata, regex, state elimination, logic, discrete math, FSM, HTTP server)
- `frontend` HTML, CSS and JavaScript front end
- `scripts` run scripts for Windows and Linux/macOS
