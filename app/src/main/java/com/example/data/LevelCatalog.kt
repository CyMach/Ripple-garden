package com.example.data

import com.example.model.LevelDefinition
import com.example.security.PondVaultCodec

/**
 * 60 handcrafted, progressively designed Puzzle Garden ponds across five atmospheric chapters:
 * - Ponds 1–10: Morning Pond
 * - Ponds 11–20: Twilight Pond
 * - Ponds 21–30: Moonlit Pond
 * - Ponds 31–45: Starlight Sanctuary (Resonance Bells)
 * - Ponds 46–60: Whispering Lanterns (Swirling Eddies)
 *
 * Level layouts, coordinates, and hint definitions are stored in a compressed, stream-obfuscated,
 * integrity-verified binary vault so raw puzzle designs are not exposed as plaintext in DEX bytecode.
 * To re-seal after authoring level edits, encode your updated list with [PondVaultCodec.encodeLevels].
 */
object LevelCatalog {

    private val sealedCatalogParts = arrayOf(
        "hizfu5I0hnbQm75+QuzpS57pxQbu5GhOp8btWZ7BlMNYoivslyWy/kzXPk5W4GDhWJEdglcWilDyw3XrbQN8O0tBK+vd",
        "FS+HtkNjX+AVqsOaWarAviCK99lXk0yVPb1u5YSPdGhBDoS+VCMAI6TcLkgY1I4qXO2f8j6t/k91j1DcDRyrD61o6ncm",
        "1KOW/wDIkM3Av205dF1+eF4le6rtATqCN1dY97UV/Qn/d/UsRO3O6bzOvje/yEPUOQjs22fU5rt5+lODv76pWuTcxXDc",
        "QFvfWiZlaoIoZ7LcMLyvtP/O3AT3gVoMH5pvTvMdRQiGXgeY1ZU2k4g78YnTsBpfbKT+9+WQ17jMqk3JzLxeLVrfs9hT",
        "/IqFTqDzgyOGknUWaUc5f63AXM2ZVGAWzTKBuHFXn+S4VLWd/3cWjp0ODPs0WqK+IPx0Gs6MWfX9ncPAn0QNLFqJtkwe",
        "2Joz/WHuZrMj8+UxvvrQumhPa5fJHyIHcV+YxIBjVAI6U0sYfmsXShpEf8SNIZ+xaszPXcPF8LE76lHoDCmNcGxi2Gkx",
        "+SvFFutO1qrblxzsHyDUvV0Of6hjXa+xSlW0dxnHCYmliU7PuH/fCEjTu7AwFMC4mHWOFWAEaIRy09II/18/5N62/vYq",
        "KovaDtYGGiTXt9Swka9EgtB0lFYaKZwYLX4B3UV1LfrQ4uoqmbBd9d2o5a+IhPtEo4LN79p/fd2SdJthDCpwt0S/WQgY",
        "x2sHglJRv9Dumcl+l8KBbNBUZaYRpawf2VfXddqdIJDjLzH4uSu11e+ZPyJbslFm/MZFpZbjCZ+U/4MfJN903V9QDmeT",
        "t5dOYPurE4gg4xnzqZQkVMtz+O4H69JhzUxLZxoES1i0ur0PrYGBXBBb2edhTpYyoJEaZo0utaMbdjdb9UsF6wgoPeYL",
        "zrbe7PygrbrGKgStaxrOFQJoAMlSiH/xDcs4b0vOpcWL5ACxKbyP5qyWXLs1UTiOitNkobvY/QAJXSXXPogzbmomcfzo",
        "4yrclwN2UekOwpRDOe7/jaZNeqB7QGCciCosynXsgOQKNa9080oGRTJYHKxEwa88Mdsh9L2PKQICBO25/BopTB+UP6J/",
        "4QfzXhT5MJX8Xw4ScLXkn0Q4yTspzFdwIHaXuuJ6BmXUg+6t9/1yC/v3lvK+twcbPyr0J9a1xA2j2dDMhqGS7rVP2nti",
        "gzoRTdhEPUI9sTpGcu+COqblBEAeGLHRimY2US+CSd6vhzh8NkS8SemGhhDh1WBh63mSGvNlPwaE3PWNjhzgdmj0dkAD",
        "gicDhQUYuVLXefZjFgvJGOHnwejtzY1/pHRl6vcS3/k770A57Djw3pcRspPYz9f05BVrd8/ou55+aRnPo6g9suYcRZ85",
        "JtlhUbR3Z1bP/q8qky0Upnmkb0/nwJZK5SPjTTw7KKTErIEqT/RtCVSX3jsRt536V5iRjmUO26mYi0iSkOLyhpCno60W",
        "uCFPKHbtoGquIEdCUgn6qx7CWo7rvhnhhxpPpuFdsuwY48ek0T9vsqi3hfVqHeu4te9nz/Jd8qhezkXQxrt7YU/RMPzO",
        "i+mFKnt+INSSoq/90PBOREJh2pbdoSS6b9cSmMk4j2hgk43g+KgHXCLB1RBCjcLpU5UGJuJa0zg4BiIKYVnfxCnXaEl7",
        "1GXNJPk480oN+YVhWj3CRnXdcmcensySHASqC9/gqDdpvGH2lF+BbPINEUUkbnrFBSWFZVghuLlHZAzYiV0DEpe4QZVo",
        "pm8CS1oGuYHAYjPxQxhdGToMahE84iAWnmrJ7fwlKKVDc6CZcGCtgjyZeAhYrKQ+9CNOXSVnYcwmgdZX8c0SJgfJFjqR",
        "j/YU7aBEU/+gxwdERsTA/kTEX6QgYuf6Od7diY2lGhuYRs9P0rxH2X21x+a164vfCPKTeM0Gi7trPUlzSo1VbgpNdsY+",
        "Zj6FS6Z0Bt6DjOPLsrq/6wGb3yMY2Hj10kPB9iuS0U3/wyiyG6CMYbInkcA/eQ7yrOJYbyyj6E2xm89bUzw1g9qMnFek",
        "Nc15QvN72ChsajkIVsAxXs2Cc4tZTWVrnVihSkyl6YtgG+4lR4k4lW/IZIkynJPQzoWqCrWUCpMP9eyqNxpaaPPM1CMx",
        "MrtiLTGGJ1inV0Sv+fHj/8OMfflfDjoZOw3P4zAqaW0kmAfX6fUbs++EqmR//SidFvzdC+I8kL/EFpJSgK5buBJH8m9yH",
        "bN+IrfBnFIK31bU6bdoesDZehcgjYdBy2FTzVDWYAIPpB1PePWQf5JovR85GhRrrUOifkbMbRyzoehAt97jJIoo3h/y5",
        "fS/CPLqLhlCR44JiUQ6Dr4Gm7kb5UwGPBDCsZQAGS+gqcoBOoxlTFtC0RJaDT5KvpjO786hJtliXiInZC0NWqAk1paom",
        "Tfc0rF3MVB8PlzSiBaB1Q4CR7WdtMoqeuq8GsDtKg3Uld/Y3hFcYQtKi848FLfnhSGq/wOR6Ai4CJFjXLOcduFumWsXE",
        "dEsg4+bjp6InzA5LSn21HDyzbUe+860us1evLT6oSmtV5UMSfp6DsVxP7EUVbmAl/v29OEIWc4HxCOIWofwonEIAqJDL",
        "OkUq2wYBf4CJYKE+rzTxOD+QuCPGz3IMNUVfNpVq19kIkBQRCxx1lr9JdUytBfXsKWxWmAq5g+XzstB/jTMJCBXjPiYN",
        "98J2uPmegsizaBZV0+C0ymZL/2b13olRoLafTGNfFw3OzLdTHUWR3OHJYkFPz7vHGjQG1khgcfxpSqgCen2iJPX7IhF4",
        "efnz+1Vi30PRRHw5NvcoSiB4KnP7UeyXx32DFaJY6XDSPOpwopqItILcrwPotZQShP5xQ6wza3bPXHsbZAOKdIVLfxfq",
        "KIFVcvgJi/YeO95VPm7T7hKYL9ZV9ms50kjjbig7F22x5bLrL4u+NY6z5iT1eIv8SrdxaeIMsR7ulqxECpieGMpUlQAE",
        "b+kjmw2O1hQ89c1pA+fY0w+3LIBSmELdxfXGQBgn6xrbovL9/s4RWmAR3gvTZ9Q2TiJpVoecmG5kVF/NaDKM5DxOQGvO",
        "/Xl/humvkvBEluqcDcvoCvfk4n8uRx0APt+j6LZw3YiXyGBgnIoRLnPXS9K02ajNTVZX0xHOMRrngZPP8zg4ITTR2mfh",
        "LWhcmR3FSQElng9NzL8ygf7fe2Om9nJCnQBP5VpM1X6T+vwz9bggICr+wK73Q6QOVliYDjUj+qxvKSbHVx9nBh9B1MV7",
        "YOfQM17Ko9w2e2yYUeqC8Dhy+ieVY52az99t/6FqKQyaYlFNM2UUSZH17yCPvtZ3aMaXFDPGMwoPoH318AKfN4nU7FhI",
        "6vWv+JjeYqHmZPbkX8s9aKSmXTszEDGl+gQidfu+nn0WIwJAPVZGvXxRINqQhWsi0wjFiDoJqRasL+710WjCqBTdb/ZC",
        "rr/sagT0K5RQvQPxTQ46ruCQina7aX3mjrp7Ytlx45xcIOV1tbsGpckD9ACgwf30g7Ls0l3xGc60G88VJq9fm5kzAt05",
        "6sQhHcbio1c3Dwp8PyXGXbalq1Py2D3aATGwedoIewLp3oO+nXQmybxMwHywprc71aUeuUVErg2k+1XJBCLcVDwWTQqk",
        "ZwOlM7Ydoa0zlCxIQW3FjWIybed3BU6ozD6GTyUm2xbrYC6NwIYVmhfQhCkBkxefFabpGd5zD9+xcpXy3ugKX4Ts/5Fk",
        "w90yt5p/oiKvXhmUo5ZidftXKbWIOjvjb4MIIH8qauxqhHxtnL099EmBbb04wb0W1yXTPxpBYajHOPvjVUQj8dZBxgGt",
        "QFXaVbBfP6+QwG3Bbtrq7b7mkPNe8/xVISom97XdXoA4r5amHFtebzP/c6yZokqABUnfL+Y7zctjkJL04gr6Id7mk0IT",
        "yxv4v/SgPpEKkomzstCXZn7J8nnrFXDooi/A10v0XcAbHNoWEyla8QkUwg5WE0rNT7VcqaZL4s28tBUwCLACrmakDXnZ",
        "l/Jz5VPVCwcuHzQr+oj8Kt8fgVumrKl50pse7x8WgCwo0Rbcb2be4Ilz0CQsa2j7fR3jRZxHOCZQKtej58TPvDydIyFS",
        "rrN4zPP7Wr5Df5zb2CYCflF0pF20qRvdKk501rN+h+l9HbH8D+x6NgQD+tUzf6OQX1uvFOXE13pGXZ2kExuXWDA1ssLe",
        "5jkTPB3gQEKZpV1MSeVfanqhD1m1vOPiwBQJ+WV6XXMJ4afeTJM+qvPRQ1+yerJD3A5Ah1fKMZ2xw5wI2ATbQPjXiUjd",
        "kRrqArxseSvZ9a4BxaOgy9T/6mNPYLtun6cUix1yeNw8UbfK72f8g+Z4LAu1yFnkZtq0DFtza5Pxnd5mEYmApAeH9hz6",
        "Uf20hy9485Z1xVVTk3TpjrOI66eoKzdDRsgdFwpyNIbz6tUw4nkW3dtG25hYmJAEEnD2O8gLXH7xqJEfGUs1TgVXGjhm",
        "wtjD2VGVSB+JEv3abOjCVVWqXIyGpoI/WiHXRLxHBxj6KGc08yuNmvIA19NKbtyAZPa8kCumn3ULGPhuR3lqcVoH9TY6",
        "NER0X7RZHmpkD0BO+VXuFOPbzU/Sloc5EB0OVOQBC9sP1DAGCU99KrYJq5+DTcZe10ByZ5R1FlazzUmy3H0OKKS17dIG",
        "MfblNbQv4BIPg9tdL+TLX0/eJ+0yp5aR/hZ0Fj/nj27cpvCPKTqqVoTz6AFyw6Bt57wxtbIJc13VZCZ+PCtdCh1xCJyK",
        "kdZwdDzqxpLKelri7sdkSqwN7O7BMb9hS0zIKcdUTduFvI347sAgI+QY7mss3FUF1TmwpaHND/CuBg6a8K3qxrENzo+5",
        "jC6kwl1CVkjzMgCEwuluglolmDeBhrIf80ZQCwwNY5ZcpBoTz6+/80hdeQ20OzTI3KoleEcb7PBlwufQR1yzMgowRwhn",
        "OhRfKdUzP9m1FV5OcOAQsE04EaRsrUPyXAENiPfBfsxrFNYo17EdNQKaxciyouRpf+v4u20pt1GZyQJgJJLt+WWYJGkh",
        "eYHWiLRQCehAQxdyXvPLTwXkLCLun4ES9W1CKuvDA4Sesd1PtXRghY0WC0TVZozWOc/cManBoecVjbri3F+7rclj4Pz9",
        "ozBCSytVI/LfxDGaMGLDNcc/rtRIAsJ37lTcxA0UUHST3vIcYkvyT8IfCuKRYyrgr03E9tBIG9fCU1Pb2gp2u9OT/cM6",
        "c+6jQn1PKkUUoLGjFfWoyC6Mh7y5IzFkApKS51kdK38r6acvjhzs0YLy2vzMMT4LbcfoAg55VSANpH5kbz93/UXjE5H8",
        "feTML/uw274OWodCMIFhc5sPXqltWkmYcJE+DSRuJEe//qTVqw/f/JGIwedxdtBnWDhw9GutINU+PnUaW/6G9fagG23HIs="
    )

    val levels: List<LevelDefinition> by lazy {
        PondVaultCodec.decodeLevels(sealedCatalogParts.joinToString(""))
    }

    fun getLevel(id: Int): LevelDefinition {
        return levels.firstOrNull { it.id == id } ?: levels.first()
    }
}
