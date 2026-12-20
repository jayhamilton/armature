import { boardStoreContract } from "./board-store.contract.js";
import { MemoryBoardStore } from "./memory-board-store.js";

boardStoreContract("MemoryBoardStore", () => new MemoryBoardStore());
