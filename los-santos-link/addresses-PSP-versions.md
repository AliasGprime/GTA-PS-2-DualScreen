# The Stories games on PSP: the other versions

The PSP bridge (platforms/android/pspbridge/src/main/cpp/PspBridge.cpp, `PSP_VERSIONS`) knows:

| Game | Version | Serial | Signature's first word |
|---|---|---|---|
| Liberty City Stories | Europe v3.00 (reference) | ULES-00151 | 0x90C7E228 |
| Liberty City Stories | Europe v1.05, v2.00 | ULES-00151 | 0x90C7E150 |
| Liberty City Stories | USA v1.05, v2.00 | ULUS-10041 | 0x90C7E090 |
| Liberty City Stories | USA v3.00 | ULUS-10041 | 0x90C7E1A8 |
| Vice City Stories | Europe (reference) | ULES-00502 | 0x93841E01 |
| Vice City Stories | USA v1.03 | ULUS-10160 | 0x93841DE1 |

v1.05 and v2.00 of a region are different builds with the same data addresses (their code differs a little).

## Method

The references are the memory dumps the PSP addresses were first found in (work/lcs_psp, work/vcs_psp). The other
versions' programs come from their discs: PSP_GAME/SYSDIR/BOOT.BIN where it is a plain ELF, else EBOOT.BIN
decrypted with PPSSPP's own decrypter (Core/ELF/PrxDecrypter.cpp built as a small PC tool; on the LCS Europe v1.05
disc, which has both, the decrypted EBOOT is byte for byte its BOOT.BIN). They are relocatable modules (PRX), so
they were relocated where the PSP loads the game, 0x08804000 (LCS USA v3.00 then matches the reference at 82 % of its
words in place), and the globals found by the code that uses them, as for the PS2 versions. Vice City Stories reads
its globals through gp, taken from each module's info (sceModuleInfo): 0x08BB2120 in the reference, as found
before, and 0x08BB1D60 in the USA version. All 23 (LCS) and 28 (VCS) addresses found; the structures' offsets are the
same in the matching code.

The signature's first word reads the clock (LCS: `lbu a3, hours`; VCS: `lbu a0, minutes(gp)`), so its immediate is
each version's clock address: a check that the two agree.

## Liberty City Stories

| v3.00 / Europe (ref) | Europe v1.05 / v2.00 | USA v1.05 / v2.00 | USA v3.00 |
|---|---|---|---|
| 0x08B35150 | 0x08B35090 | 0x08B34FD0 | 0x08B350D0 |
| 0x08B4C5BC | 0x08B4C4EC | 0x08B4C42C | 0x08B4C53C |
| 0x08B4C5C0 | 0x08B4C4F0 | 0x08B4C430 | 0x08B4C540 |
| 0x08B4C5CC | 0x08B4C4FC | 0x08B4C43C | 0x08B4C54C |
| 0x08B58C1C | 0x08B58B1C | 0x08B58A5C | 0x08B58B9C |
| 0x08B5E1EC | 0x08B5E114 | 0x08B5E054 | 0x08B5E16C |
| 0x08B5E228 | 0x08B5E150 | 0x08B5E090 | 0x08B5E1A8 |
| 0x08B5E229 | 0x08B5E151 | 0x08B5E091 | 0x08B5E1A9 |
| 0x08B5E294 | 0x08B5E1BC | 0x08B5E0FC | 0x08B5E214 |
| 0x08B5E504 | 0x08B5E42C | 0x08B5E36C | 0x08B5E484 |
| 0x08B5E506 | 0x08B5E42E | 0x08B5E36E | 0x08B5E486 |
| 0x08B5E578 | 0x08B5E4A0 | 0x08B5E3E0 | 0x08B5E4F8 |
| 0x08B5E588 | 0x08B5E4B0 | 0x08B5E3F0 | 0x08B5E508 |
| 0x08B656E0 | 0x08B65620 | 0x08B65560 | 0x08B65660 |
| 0x08B89B90 | 0x08B89AD0 | 0x08B89A10 | 0x08B89B10 |
| 0x08E4AAA0 | 0x08E4A9E0 | 0x08E4A920 | 0x08E4AA20 |

## Vice City Stories

The code is 0x338 to 0x394 bytes nearer; the globals 0x3C0 or 0x3E0.

| v3.00 / Europe (ref) | USA (ULUS-10160) |
|---|---|
| 0x08BABBC0 | 0x08BAB800 |
| 0x08BAE2B8 | 0x08BADEF8 |
| 0x08BAE2BC | 0x08BADEFC |
| 0x08BAE2C8 | 0x08BADF08 |
| 0x08BB1808 | 0x08BB1448 |
| 0x08BB3818 | 0x08BB3438 |
| 0x08BB381C | 0x08BB343C |
| 0x08BB38B8 | 0x08BB34D8 |
| 0x08BB3F20 | 0x08BB3B40 |
| 0x08BB3F21 | 0x08BB3B41 |
| 0x08BB3FB8 | 0x08BB3BD8 |
| 0x08BB41D8 | 0x08BB3DF8 |
| 0x08BB41E0 | 0x08BB3E00 |
| 0x08BB41E8 | 0x08BB3E08 |
| 0x08BB496C | 0x08BB458C |
| 0x08BDE870 | 0x08BDE4B0 |
| 0x08C726C8 | 0x08C72308 |
