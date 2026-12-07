// SPDX-FileCopyrightText: 2026 ARMSX2 contributors
// SPDX-License-Identifier: GPL-3.0+

#pragma once

// SA Companion (https://github.com/Gamersmood/SA-Companion) for GTA San Andreas PS2 (USA v1.03, SLUS-20946):
// the PDA app on a dual-screen handheld's second screen. Once a frame this reads the game's memory and writes the
// files the app reads in its shared folder, and applies what the app asks for. See SACompanion.cpp.
namespace SACompanion
{
	// Called once a frame on the CPU thread (VMManager::Internal::VSyncOnCPUThread).
	void OnVSync();

	// A new game (or none) is running: forget what was learned about the previous one.
	void Reset();

	// A disc sector was read (any thread). Drives the loading turbo.
	void NoteLoadActivity();

	// A memory card block was read (any thread). Drives the loading turbo on the "Loading data" screen.
	void NoteCardRead();
} // namespace SACompanion
